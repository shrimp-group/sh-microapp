package com.wkclz.micro.wxapp.bean;

import com.wkclz.micro.testsupport.CopyCoverageTestSupport;
import com.wkclz.micro.wxapp.bean.entity.WxappConfig;
import com.wkclz.micro.wxapp.bean.entity.WxappLoginLog;
import com.wkclz.micro.wxapp.bean.entity.WxappUser;
import com.wkclz.micro.wxapp.bean.req.WxMaLoginReq;
import com.wkclz.micro.wxapp.bean.req.WxMaMobileBindReq;
import com.wkclz.micro.wxapp.bean.req.WxMaPhoneReq;
import com.wkclz.micro.wxapp.bean.req.WxMaUserInfoUpdateReq;
import com.wkclz.micro.wxapp.bean.req.WxappConfigCreateReq;
import com.wkclz.micro.wxapp.bean.req.WxappConfigInfoReq;
import com.wkclz.micro.wxapp.bean.req.WxappConfigPageReq;
import com.wkclz.micro.wxapp.bean.req.WxappConfigRemoveReq;
import com.wkclz.micro.wxapp.bean.req.WxappConfigUpdateReq;
import com.wkclz.micro.wxapp.bean.req.WxappUserPageReq;
import com.wkclz.micro.wxapp.bean.resp.WxMaUserInfoResp;
import com.wkclz.micro.wxapp.bean.resp.WxappConfigPageResp;
import com.wkclz.micro.wxapp.bean.resp.WxappConfigResp;
import com.wkclz.micro.wxapp.bean.resp.WxappUserPageResp;
import com.wkclz.micro.wxapp.bean.vo.WxMaAppInfo;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * bean 包全量覆盖测试：
 * Req/Resp/VO 通过 CopyCoverageTestSupport.coverAll 安全遍历（无手写拷贝方法）；
 * 3 个实体的手写 copy/copyIfNotNull 在此逐方法覆盖全部分支（含 BaseEntity 父类字段断言）。
 */
class BeanCopyCoverageTest {

    /**
     * bean 包下全部类（entity/req/resp/vo），供 coverAll 遍历
     */
    private static List<Class<?>> allBeanClasses() {
        return List.of(
                // entity
                WxappConfig.class,
                WxappUser.class,
                WxappLoginLog.class,
                // req
                WxMaLoginReq.class,
                WxMaMobileBindReq.class,
                WxMaPhoneReq.class,
                WxMaUserInfoUpdateReq.class,
                WxappConfigCreateReq.class,
                WxappConfigInfoReq.class,
                WxappConfigPageReq.class,
                WxappConfigRemoveReq.class,
                WxappConfigUpdateReq.class,
                WxappUserPageReq.class,
                // resp
                WxMaUserInfoResp.class,
                WxappConfigPageResp.class,
                WxappConfigResp.class,
                WxappUserPageResp.class,
                // vo
                WxMaAppInfo.class
        );
    }

    @Test
    void shouldEnumerateAllBeanClasses() {
        // 无手写拷贝方法的类安全遍历；实体类的拷贝断言见下方专项用例
        CopyCoverageTestSupport.coverAll(allBeanClasses().stream()
                .filter(type -> !WxappConfig.class.equals(type))
                .filter(type -> !WxappUser.class.equals(type))
                .filter(type -> !WxappLoginLog.class.equals(type))
                .toList());
    }

    @Test
    void shouldInstantiateAllBeanClasses() throws Exception {
        for (Class<?> type : allBeanClasses()) {
            var ctor = type.getDeclaredConstructor();
            ctor.setAccessible(true);
            org.junit.jupiter.api.Assertions.assertNotNull(ctor.newInstance(),
                type.getSimpleName() + " should be instantiable");
        }
    }

    @Test
    void wxappConfigCopyShouldCoverAllBranches() {
        WxappConfig source = filledConfig();
        WxappConfig copied = WxappConfig.copy(source, null);
        assertEquals(source.getId(), copied.getId());
        assertEquals(source.getTenantCode(), copied.getTenantCode());
        assertEquals(source.getAppId(), copied.getAppId());
        assertEquals(source.getAppSecret(), copied.getAppSecret());
        assertEquals(source.getCertPem(), copied.getCertPem());
        assertEquals(source.getKeyPem(), copied.getKeyPem());
        assertEquals(source.getAppToken(), copied.getAppToken());
        assertEquals(source.getAesKey(), copied.getAesKey());
        assertEquals(source.getSort(), copied.getSort());
        assertEquals(source.getCreateTime(), copied.getCreateTime());
        assertEquals(source.getCreateBy(), copied.getCreateBy());
        assertEquals(source.getUpdateTime(), copied.getUpdateTime());
        assertEquals(source.getUpdateBy(), copied.getUpdateBy());
        assertEquals(source.getRemark(), copied.getRemark());
        assertEquals(source.getVersion(), copied.getVersion());

        WxappConfig target = new WxappConfig();
        assertSame(target, WxappConfig.copy(null, target));

        WxappConfig incrementalTarget = new WxappConfig();
        WxappConfig.copyIfNotNull(filledConfig(), incrementalTarget);
        assertEquals(source.getAppId(), incrementalTarget.getAppId());
        assertEquals(source.getAppToken(), incrementalTarget.getAppToken());
        assertEquals(source.getVersion(), incrementalTarget.getVersion());

        WxappConfig keepTarget = filledConfig();
        WxappConfig afterCopy = WxappConfig.copyIfNotNull(new WxappConfig(), keepTarget);
        assertSame(keepTarget, afterCopy);
        assertEquals("wx0123456789abcdef01", afterCopy.getAppId());
        assertNull(keepTarget.getCertPem());
    }

    @Test
    void wxappUserCopyShouldCoverAllBranches() {
        WxappUser source = filledUser();
        WxappUser copied = WxappUser.copy(source, null);
        assertEquals(source.getId(), copied.getId());
        assertEquals(source.getUserCode(), copied.getUserCode());
        assertEquals(source.getNickname(), copied.getNickname());
        assertEquals(source.getAppId(), copied.getAppId());
        assertEquals(source.getOpenId(), copied.getOpenId());
        assertEquals(source.getUnionId(), copied.getUnionId());
        assertEquals(source.getMobile(), copied.getMobile());
        assertEquals(source.getEmail(), copied.getEmail());
        assertEquals(source.getGender(), copied.getGender());
        assertEquals(source.getAvatar(), copied.getAvatar());
        assertEquals(source.getLoginTimes(), copied.getLoginTimes());
        assertEquals(source.getRemark(), copied.getRemark());
        assertEquals(source.getVersion(), copied.getVersion());

        WxappUser target = new WxappUser();
        assertSame(target, WxappUser.copy(null, target));

        WxappUser incrementalTarget = new WxappUser();
        WxappUser.copyIfNotNull(filledUser(), incrementalTarget);
        assertEquals(source.getOpenId(), incrementalTarget.getOpenId());
        assertEquals(source.getMobile(), incrementalTarget.getMobile());
        assertEquals(source.getLoginTimes(), incrementalTarget.getLoginTimes());

        WxappUser keepTarget = filledUser();
        WxappUser afterCopy = WxappUser.copyIfNotNull(new WxappUser(), keepTarget);
        assertSame(keepTarget, afterCopy);
        assertEquals("U001", afterCopy.getUserCode());
        assertNull(keepTarget.getMobile());
    }

    @Test
    void wxappLoginLogCopyShouldCoverAllBranches() {
        WxappLoginLog source = filledLoginLog();
        WxappLoginLog copied = WxappLoginLog.copy(source, null);
        assertEquals(source.getId(), copied.getId());
        assertEquals(source.getUserCode(), copied.getUserCode());
        assertEquals(source.getOpenId(), copied.getOpenId());
        assertEquals(source.getLoginIp(), copied.getLoginIp());
        assertEquals(source.getCreateTime(), copied.getCreateTime());
        assertEquals(source.getCreateBy(), copied.getCreateBy());
        assertEquals(source.getRemark(), copied.getRemark());
        assertEquals(source.getVersion(), copied.getVersion());

        WxappLoginLog target = new WxappLoginLog();
        assertSame(target, WxappLoginLog.copy(null, target));

        WxappLoginLog incrementalTarget = new WxappLoginLog();
        WxappLoginLog.copyIfNotNull(filledLoginLog(), incrementalTarget);
        assertEquals(source.getOpenId(), incrementalTarget.getOpenId());
        assertEquals(source.getLoginIp(), incrementalTarget.getLoginIp());
        assertEquals(source.getVersion(), incrementalTarget.getVersion());

        WxappLoginLog keepTarget = filledLoginLog();
        WxappLoginLog afterCopy = WxappLoginLog.copyIfNotNull(new WxappLoginLog(), keepTarget);
        assertSame(keepTarget, afterCopy);
        assertEquals("U001", afterCopy.getUserCode());
        assertNull(keepTarget.getOpenId());
    }

    // ---------- 全字段测试数据 ----------

    private WxappConfig filledConfig() {
        WxappConfig config = new WxappConfig();
        config.setId(1L);
        config.setTenantCode("T001");
        config.setAppId("wx0123456789abcdef01");
        config.setAppSecret("secret");
        config.setCertPem(null);
        config.setKeyPem(null);
        config.setAppToken("token");
        config.setAesKey("aes");
        config.setSort(1);
        config.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        config.setCreateBy("admin");
        config.setUpdateTime(LocalDateTime.of(2026, 1, 2, 0, 0));
        config.setUpdateBy("ops");
        config.setRemark("remark");
        config.setVersion(3);
        return config;
    }

    private WxappUser filledUser() {
        WxappUser user = new WxappUser();
        user.setId(2L);
        user.setUserCode("U001");
        user.setNickname("nick");
        user.setAppId("wx0123456789abcdef01");
        user.setOpenId("openid");
        user.setUnionId("unionid");
        user.setMobile(null);
        user.setEmail("mail@test.com");
        user.setGender(1);
        user.setAvatar("avatar");
        user.setLoginTimes(3);
        user.setSort(1);
        user.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        user.setCreateBy("admin");
        user.setUpdateTime(LocalDateTime.of(2026, 1, 2, 0, 0));
        user.setUpdateBy("ops");
        user.setRemark("remark");
        user.setVersion(3);
        return user;
    }

    private WxappLoginLog filledLoginLog() {
        WxappLoginLog loginLog = new WxappLoginLog();
        loginLog.setId(3L);
        loginLog.setUserCode("U001");
        loginLog.setOpenId(null);
        loginLog.setLoginIp("127.0.0.1");
        loginLog.setSort(1);
        loginLog.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        loginLog.setCreateBy("admin");
        loginLog.setUpdateTime(LocalDateTime.of(2026, 1, 2, 0, 0));
        loginLog.setUpdateBy("ops");
        loginLog.setRemark("remark");
        loginLog.setVersion(3);
        return loginLog;
    }

}
