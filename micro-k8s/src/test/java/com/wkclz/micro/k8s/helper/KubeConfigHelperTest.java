package com.wkclz.micro.k8s.helper;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.k8s.bean.entity.K8sConfig;
import com.wkclz.micro.k8s.mapper.K8sConfigMapper;
import io.kubernetes.client.openapi.ApiClient;
import io.kubernetes.client.openapi.auth.ApiKeyAuth;
import okhttp3.Interceptor;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import javax.net.ssl.ManagerFactoryParameters;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactorySpi;
import javax.net.ssl.X509TrustManager;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Provider;
import java.security.Security;
import java.security.cert.X509Certificate;
import java.security.interfaces.RSAPrivateCrtKey;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * KubeConfigHelper 单元测试：集群配置加载全走内存 mock（不连真实集群），
 * 证书分支用 BouncyCastle 现场生成自签名证书；覆盖缓存命中/缺失、token、
 * CA、客户端证书、私钥格式降级链（PKCS8-RSA → PKCS8-EC → PKCS1 → 失败）与流式日志客户端。
 */
@ExtendWith(MockitoExtension.class)
class KubeConfigHelperTest {

    @Mock
    private K8sConfigMapper k8sConfigMapper;

    private KubeConfigHelper helper;

    @BeforeEach
    void setUp() throws Exception {
        helper = new KubeConfigHelper();
        ReflectionTestUtils.setField(helper, "k8sConfigMapper", k8sConfigMapper);
        cacheClient().clear();
        cacheTime().clear();
    }

    @AfterEach
    void cleanTmpKube() throws IOException {
        // 删除测试期间落盘的 kube 配置目录，保证下个用例 writeConfigInfo 走 mkdirs 分支
        File dir = new File("tmp/kube");
        if (dir.exists()) {
            deleteRecursively(dir);
        }
    }

    private static void deleteRecursively(File file) throws IOException {
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                deleteRecursively(child);
            }
        }
        Files.deleteIfExists(file.toPath());
    }

    // ---------- 基础分支 ----------

    @Test
    void getApiClientShouldRejectBlankClusterName() {
        ValidationException ex = assertThrows(ValidationException.class, () -> helper.getApiClient(""));
        assertEquals("clusterName 不能为空", ex.getMessage());
    }

    @Test
    void getApiClientShouldReturnCachedClient() throws Exception {
        ApiClient cached = new ApiClient();
        cacheClient().put("cache-cluster", cached);
        cacheTime().put("cache-cluster", System.currentTimeMillis());

        assertSame(cached, helper.getApiClient("cache-cluster"));
    }

    @Test
    void getApiClientShouldThrowWhenConfigMissing() {
        when(k8sConfigMapper.selectOneByEntity(any(K8sConfig.class))).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> helper.getApiClient("missing-cluster"));
        assertEquals("missing-cluster 不存在，请先完成配置", ex.getMessage());
    }

    @Test
    void getApiClientShouldThrowWhenKubeConfigBlank() {
        K8sConfig config = new K8sConfig();
        config.setClusterName("blank-cluster");
        config.setKubeConfig(" ");
        when(k8sConfigMapper.selectOneByEntity(any(K8sConfig.class))).thenReturn(config);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> helper.getApiClient("blank-cluster"));
        assertEquals("blank-cluster 配置中没有包含授权信息，请检查", ex.getMessage());
    }

    @Test
    void getApiClientShouldWrapLoadFailure() {
        stubConfig("broken-cluster", "not: valid: yaml: [");

        ValidationException ex = assertThrows(ValidationException.class,
                () -> helper.getApiClient("broken-cluster"));
        assertEquals("创建集群 broken-cluster 的 ApiClient 失败", ex.getMessage());
    }

    @Test
    void getApiClientShouldBuildTokenOnlyClientWithoutCert() throws Exception {
        stubConfig("token-cluster", kubeConfig("https://localhost:6443", null, null, null, true));

        ApiClient client = helper.getApiClient("token-cluster");

        assertEquals("https://localhost:6443", client.getBasePath());
        assertEquals("abc123", ((ApiKeyAuth) client.getAuthentications().get("BearerToken")).getApiKey());
        assertFalse(client.isVerifyingSsl());
        // 二次获取命中缓存
        assertSame(client, helper.getApiClient("token-cluster"));
    }

    @Test
    void getApiClientShouldHitCacheInDoubleCheckWhenConcurrent() throws Exception {
        // 双检锁：慢加载期间并发请求在 synchronized 内二次命中缓存
        K8sConfig config = new K8sConfig();
        config.setClusterName("race-cluster");
        config.setKubeConfig(kubeConfig("https://localhost:6443", null, null, null, true));
        when(k8sConfigMapper.selectOneByEntity(any(K8sConfig.class))).thenAnswer(inv -> {
            Thread.sleep(400);
            return config;
        });

        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            java.util.concurrent.Future<ApiClient> first = pool.submit(() -> helper.getApiClient("race-cluster"));
            Thread.sleep(150);
            java.util.concurrent.Future<ApiClient> second = pool.submit(() -> helper.getApiClient("race-cluster"));
            assertNotNull(first.get(10, java.util.concurrent.TimeUnit.SECONDS));
            assertNotNull(second.get(10, java.util.concurrent.TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void getApiClientShouldBuildCaOnlyClient() throws Exception {
        String caPem = pemOfSelfSignedCert(rsaKeyPair());
        stubConfig("ca-cluster", kubeConfig("https://localhost:6443",
                base64(caPem), null, null, false));

        ApiClient client = helper.getApiClient("ca-cluster");

        assertTrue(client.isVerifyingSsl());
        assertNotNull(client.getHttpClient());
    }

    @Test
    void getApiClientShouldBuildClientCertClientWithoutCa() throws Exception {
        KeyPair keyPair = rsaKeyPair();
        String certPem = pemOfSelfSignedCert(keyPair);
        String keyPem = pemOfPkcs8(keyPair.getPrivate());
        stubConfig("cert-cluster", kubeConfig("https://localhost:6443",
                null, base64(certPem), base64(keyPem), false));

        ApiClient client = helper.getApiClient("cert-cluster");

        // 客户端证书配置成功时不改动 verifyingSsl 标志，仅替换带证书的 http client
        assertTrue(client.isVerifyingSsl());
        assertNotNull(client.getHttpClient().sslSocketFactory());
    }

    @Test
    void getApiClientShouldBuildClientCertClientWithCa() throws Exception {
        KeyPair keyPair = rsaKeyPair();
        String certPem = pemOfSelfSignedCert(keyPair);
        String keyPem = pemOfPkcs8(keyPair.getPrivate());
        String caPem = pemOfSelfSignedCert(rsaKeyPair());
        stubConfig("cert-ca-cluster", kubeConfig("https://localhost:6443",
                base64(caPem), base64(certPem), base64(keyPem), false));

        ApiClient client = helper.getApiClient("cert-ca-cluster");

        assertTrue(client.isVerifyingSsl());
        assertNotNull(client.getHttpClient());
    }

    @Test
    void getApiClientShouldDisableSslWhenCaBroken() {
        // "x-not-base64-x" 非 base64 亦非证书：解码降级后证书解析失败，CA 分支吞掉异常并关闭校验
        stubConfig("bad-ca-cluster", kubeConfig("https://localhost:6443",
                "x-not-base64-x", null, null, false));

        ApiClient client = assertDoesNotThrow(() -> helper.getApiClient("bad-ca-cluster"));
        assertFalse(client.isVerifyingSsl());
    }

    @Test
    void getApiClientShouldDisableSslWhenClientKeyBroken() throws Exception {
        String certPem = pemOfSelfSignedCert(rsaKeyPair());
        stubConfig("bad-key-cluster", kubeConfig("https://localhost:6443",
                null, base64(certPem), "x-not-base64-x", false));

        ApiClient client = assertDoesNotThrow(() -> helper.getApiClient("bad-key-cluster"));
        assertFalse(client.isVerifyingSsl());
    }

    // ---------- 各分组 API 构造 ----------

    @Test
    void allGetApiMethodsShouldReturnApiFromCachedClient() throws Exception {
        cacheClient().put("api-cluster", new ApiClient());
        cacheTime().put("api-cluster", System.currentTimeMillis());

        assertNotNull(helper.getCoreV1Api("api-cluster"));
        assertNotNull(helper.getAppsV1Api("api-cluster"));
        assertNotNull(helper.getPolicyV1Api("api-cluster"));
        assertNotNull(helper.getBatchV1Api("api-cluster"));
        assertNotNull(helper.getStorageV1Api("api-cluster"));
        assertNotNull(helper.getApiextensionsV1Api("api-cluster"));
        assertNotNull(helper.getRbacAuthorizationV1Api("api-cluster"));
        assertNotNull(helper.getNetworkingV1Api("api-cluster"));
        assertNotNull(helper.getDiscoveryV1Api("api-cluster"));
    }

    // ---------- 流式日志客户端 ----------

    @Test
    void getStreamLogApiClientShouldBuildNoTimeoutHttp1ClientAndCopyToken() throws Exception {
        ApiClient cached = new ApiClient();
        cached.setApiKey("token");
        cached.setApiKeyPrefix("Bearer");
        cached.setBasePath("https://localhost:6443");
        cacheClient().put("stream-cluster", cached);
        cacheTime().put("stream-cluster", System.currentTimeMillis());

        ApiClient stream = helper.getStreamLogApiClient("stream-cluster");

        assertEquals("https://localhost:6443", stream.getBasePath());
        assertEquals(0L, stream.getHttpClient().readTimeoutMillis());
        assertEquals(List.of(Protocol.HTTP_1_1), stream.getHttpClient().protocols());
        assertEquals("token", ((ApiKeyAuth) stream.getAuthentications().get("BearerToken")).getApiKey());

        // 直接调用日志拦截器，覆盖请求/响应日志 lambda 行
        List<Interceptor> interceptors = stream.getHttpClient().interceptors();
        Interceptor logging = interceptors.get(interceptors.size() - 1);
        Interceptor.Chain chain = mock(Interceptor.Chain.class);
        Request request = new Request.Builder().url("https://localhost:6443/log").build();
        Response response = new Response.Builder()
                .request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK").build();
        when(chain.request()).thenReturn(request);
        when(chain.proceed(any(Request.class))).thenReturn(response);

        assertEquals(200, logging.intercept(chain).code());
    }

    // ---------- writeConfigInfo 私有静态方法 ----------

    @Test
    void writeConfigInfoShouldRejectBlankInput() throws Exception {
        Method method = declaredStatic("writeConfigInfo", String.class, String.class);
        assertThrows(InvocationTargetException.class, () -> method.invoke(null, "", "ctx"));
        assertThrows(InvocationTargetException.class, () -> method.invoke(null, "name", " "));
    }

    @Test
    void writeConfigInfoShouldSwallowIoErrorForIllegalPath() throws Exception {
        Method method = declaredStatic("writeConfigInfo", String.class, String.class);
        // 子目录不存在时 createNewFile 失败，异常被吞掉并返回路径
        String path = (String) method.invoke(null, "sub/dir", "ctx");
        assertNotNull(path);
        assertTrue(path.endsWith("sub/dir"));
    }

    // ---------- 私钥解析降级链 ----------

    @Test
    void parsePrivateKeyShouldSupportRsaPkcs8() throws Exception {
        Method method = declaredStatic("parsePrivateKey", byte[].class);
        KeyPair keyPair = rsaKeyPair();
        PrivateKey key = (PrivateKey) method.invoke(null, keyPair.getPrivate().getEncoded());
        assertNotNull(key);
    }

    @Test
    void parsePrivateKeyShouldSupportEcPkcs8() throws Exception {
        Method method = declaredStatic("parsePrivateKey", byte[].class);
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(256);
        PrivateKey key = (PrivateKey) method.invoke(null, generator.generateKeyPair().getPrivate().getEncoded());
        assertNotNull(key);
    }

    @Test
    void parsePrivateKeyShouldSupportRsaPkcs1() throws Exception {
        Method method = declaredStatic("parsePrivateKey", byte[].class);
        byte[] pkcs1 = pemToDerBytes(pemOfPkcs1(rsaKeyPair()));
        PrivateKey key = (PrivateKey) method.invoke(null, pkcs1);
        assertNotNull(key);
    }

    @Test
    void parsePrivateKeyShouldThrowWhenAllFormatsFail() throws Exception {
        Method method = declaredStatic("parsePrivateKey", byte[].class);
        assertThrows(InvocationTargetException.class,
                () -> method.invoke(null, "not-a-key".getBytes(StandardCharsets.UTF_8)));
    }

    // ---------- 证书数据解码 ----------

    @Test
    void decodeKubeConfigDataShouldCoverAllFormats() throws Exception {
        Method method = declaredStatic("decodeKubeConfigData", String.class);
        assertNull(method.invoke(null, (Object) null));
        String pem = "-----BEGIN CERTIFICATE-----\npem\n-----END CERTIFICATE-----";
        assertArrayEquals(pem.getBytes(StandardCharsets.UTF_8),
                (byte[]) method.invoke(null, pem));
        assertArrayEquals("data".getBytes(StandardCharsets.UTF_8),
                (byte[]) method.invoke(null, base64("data")));
        assertArrayEquals("@@@".getBytes(StandardCharsets.UTF_8),
                (byte[]) method.invoke(null, "@@@"));
    }

    @Test
    void pemToDerShouldStripHeaders() throws Exception {
        Method method = declaredStatic("pemToDer", byte[].class);
        String pem = pemOfPkcs8(rsaKeyPair().getPrivate());
        byte[] der = (byte[]) method.invoke(null, pem.getBytes(StandardCharsets.UTF_8));
        assertNotNull(der);
        assertTrue(der.length > 0);
    }

    @Test
    void encodeAsn1LengthShouldCoverAllLengthForms() throws Exception {
        Method method = declaredStatic("encodeAsn1Length", int.class);
        // 短长度
        assertArrayEquals(new byte[]{0x05}, (byte[]) method.invoke(null, 5));
        // 中长度 128~255：两字节 0x81 形式
        assertArrayEquals(new byte[]{(byte) 0x81, (byte) 200}, (byte[]) method.invoke(null, 200));
        // 超长 65536+：防御性抛出
        assertThrows(InvocationTargetException.class, () -> method.invoke(null, 70000));
    }

    // ---------- 信任管理器 ----------

    @Test
    void buildTrustManagerShouldReturnX509TrustManager() throws Exception {
        Method method = declaredStatic("buildTrustManager", byte[].class);
        String caPem = pemOfSelfSignedCert(rsaKeyPair());
        TrustManager manager = (TrustManager) method.invoke(null, caPem.getBytes(StandardCharsets.UTF_8));
        assertTrue(manager instanceof X509TrustManager);
    }

    @Test
    void buildTrustManagerShouldThrowWhenNoX509Found() throws Exception {
        // 注册返回非 X509 TrustManager 的测试 Provider，覆盖防御性 throw 行
        Provider provider = new TestTlsProvider();
        Security.addProvider(provider);
        String original = Security.getProperty("ssl.TrustManagerFactory.algorithm");
        Security.setProperty("ssl.TrustManagerFactory.algorithm", "TestK8sTMF");
        try {
            Method method = declaredStatic("buildTrustManager", byte[].class);
            String caPem = pemOfSelfSignedCert(rsaKeyPair());
            assertThrows(InvocationTargetException.class,
                    () -> method.invoke(null, caPem.getBytes(StandardCharsets.UTF_8)));
        } finally {
            Security.setProperty("ssl.TrustManagerFactory.algorithm", original);
            Security.removeProvider("TestK8sSec");
        }
    }

    @Test
    void buildInsecureTrustManagerShouldAcceptAnything() throws Exception {
        Method method = declaredStatic("buildInsecureTrustManager");
        X509TrustManager manager = (X509TrustManager) method.invoke(null);
        manager.checkClientTrusted(null, null);
        manager.checkServerTrusted(null, null);
        assertEquals(0, manager.getAcceptedIssuers().length);
    }

    // ---------- SSL 配置私有方法 ----------

    @Test
    void configureClientCertSslShouldBuildFullClientWithCa() throws Exception {
        Method method = declaredStatic("configureClientCertSsl",
                ApiClient.class, String.class, String.class, String.class);
        KeyPair keyPair = rsaKeyPair();
        ApiClient client = new ApiClient();
        String caPem = pemOfSelfSignedCert(rsaKeyPair());
        method.invoke(null, client, caPem, pemOfSelfSignedCert(keyPair), pemOfPkcs8(keyPair.getPrivate()));
        assertTrue(client.isVerifyingSsl());
        assertNotNull(client.getHttpClient().sslSocketFactory());
        // 直调 hostnameVerifier lambda，覆盖放行所有主机名的分支
        assertTrue(client.getHttpClient().hostnameVerifier().verify("any-host", null));
    }

    @Test
    void configureClientCertSslShouldDisableSslWhenKeyInvalid() throws Exception {
        Method method = declaredStatic("configureClientCertSsl",
                ApiClient.class, String.class, String.class, String.class);
        ApiClient client = new ApiClient();
        String certPem = pemOfSelfSignedCert(rsaKeyPair());
        method.invoke(null, client, null, certPem, "not-base64");
        assertTrue(!client.isVerifyingSsl());
    }

    @Test
    void configureCaOnlySslShouldBuildClient() throws Exception {
        Method method = declaredStatic("configureCaOnlySsl", ApiClient.class, String.class);
        ApiClient client = new ApiClient();
        String caPem = pemOfSelfSignedCert(rsaKeyPair());
        method.invoke(null, client, caPem);
        assertTrue(client.isVerifyingSsl());
        assertNotNull(client.getHttpClient().sslSocketFactory());
        // 直调 hostnameVerifier lambda，覆盖放行所有主机名的分支
        assertTrue(client.getHttpClient().hostnameVerifier().verify("any-host", null));
    }

    @Test
    void configureCaOnlySslShouldDisableSslWhenCaInvalid() throws Exception {
        Method method = declaredStatic("configureCaOnlySsl", ApiClient.class, String.class);
        ApiClient client = new ApiClient();
        method.invoke(null, client, "not-base64");
        assertTrue(!client.isVerifyingSsl());
    }

    // ---------- 工具方法 ----------

    private static class TestTlsProvider extends Provider {
        TestTlsProvider() {
            super("TestK8sSec", "1.0", "k8s test tls provider");
            put("TrustManagerFactory.TestK8sTMF", NoX509TrustManagerFactory.class.getName());
        }
    }

    public static class NoX509TrustManagerFactory extends TrustManagerFactorySpi {
        protected void engineInit(java.security.KeyStore keyStore) {
        }

        protected void engineInit(ManagerFactoryParameters params) {
        }

        protected TrustManager[] engineGetTrustManagers() {
            return new TrustManager[]{new TrustManager() { }};
        }
    }

    private Method declaredStatic(String name, Class<?>... params) throws Exception {
        Method method = KubeConfigHelper.class.getDeclaredMethod(name, params);
        method.setAccessible(true);
        return method;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> cacheClient() throws Exception {
        java.lang.reflect.Field field = KubeConfigHelper.class.getDeclaredField("CACHE_CLIENT");
        field.setAccessible(true);
        return (Map<String, Object>) field.get(null);
    }

    private static Map<String, Long> cacheTime() throws Exception {
        java.lang.reflect.Field field = KubeConfigHelper.class.getDeclaredField("LAST_CACHE_TIME");
        field.setAccessible(true);
        return (Map<String, Long>) field.get(null);
    }

    private void stubConfig(String clusterName, String kubeConfig) {
        K8sConfig config = new K8sConfig();
        config.setClusterName(clusterName);
        config.setKubeConfig(kubeConfig);
        when(k8sConfigMapper.selectOneByEntity(any(K8sConfig.class))).thenReturn(config);
    }

    private static String kubeConfig(String server, String caData, String certData, String keyData, boolean withToken) {
        StringBuilder sb = new StringBuilder();
        sb.append("apiVersion: v1\nkind: Config\n");
        sb.append("clusters:\n  - cluster:\n      server: ").append(server).append("\n");
        if (caData != null) {
            sb.append("      certificate-authority-data: ").append(caData).append("\n");
        }
        sb.append("    name: test\n");
        sb.append("contexts:\n  - context:\n      cluster: test\n      user: test\n    name: test\n");
        sb.append("current-context: test\n");
        sb.append("users:\n  - name: test\n    user:\n");
        if (withToken) {
            sb.append("      token: abc123\n");
        }
        if (certData != null) {
            sb.append("      client-certificate-data: ").append(certData).append("\n");
        }
        if (keyData != null) {
            sb.append("      client-key-data: ").append(keyData).append("\n");
        }
        return sb.toString();
    }

    private static String base64(String text) {
        return Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    private static KeyPair rsaKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    private static String pemOfSelfSignedCert(KeyPair keyPair) throws Exception {
        X500Name subject = new X500Name("CN=k8s-test");
        long now = System.currentTimeMillis();
        JcaX509v3CertificateBuilder builder = new JcaX509v3CertificateBuilder(
                subject, BigInteger.valueOf(now),
                new Date(now - 3600_000L), new Date(now + 3600_0000L),
                subject, keyPair.getPublic());
        var holder = builder.build(new JcaContentSignerBuilder("SHA256withRSA")
                .build(keyPair.getPrivate()));
        X509Certificate cert = new JcaX509CertificateConverter().getCertificate(holder);
        return "-----BEGIN CERTIFICATE-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.UTF_8)).encodeToString(cert.getEncoded())
                + "\n-----END CERTIFICATE-----\n";
    }

    private static String pemOfPkcs8(PrivateKey privateKey) {
        return "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.UTF_8))
                .encodeToString(privateKey.getEncoded())
                + "\n-----END PRIVATE KEY-----\n";
    }

    private static String pemOfPkcs1(KeyPair keyPair) throws IOException {
        RSAPrivateCrtKey crt = (RSAPrivateCrtKey) keyPair.getPrivate();
        org.bouncycastle.asn1.pkcs.RSAPrivateKey pkcs1 = new org.bouncycastle.asn1.pkcs.RSAPrivateKey(
                crt.getModulus(), crt.getPublicExponent(), crt.getPrivateExponent(),
                crt.getPrimeP(), crt.getPrimeQ(), crt.getPrimeExponentP(), crt.getPrimeExponentQ(),
                crt.getCrtCoefficient());
        return "-----BEGIN RSA PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.UTF_8)).encodeToString(pkcs1.getEncoded("DER"))
                + "\n-----END RSA PRIVATE KEY-----\n";
    }

    private static byte[] pemToDerBytes(String pem) {
        String content = pem.replace("-----BEGIN RSA PRIVATE KEY-----", "")
                .replace("-----END RSA PRIVATE KEY-----", "")
                .replaceAll("\\s", "");
        return Base64.getDecoder().decode(content);
    }
}
