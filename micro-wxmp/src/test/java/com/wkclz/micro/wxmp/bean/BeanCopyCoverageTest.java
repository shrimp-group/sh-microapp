package com.wkclz.micro.wxmp.bean;

import com.wkclz.micro.wxmp.bean.dto.WxMpAppInfo;
import com.wkclz.micro.wxmp.bean.entity.WxmpConfig;
import com.wkclz.micro.wxmp.bean.entity.WxmpKfMsg;
import com.wkclz.micro.wxmp.bean.entity.WxmpLoginLog;
import com.wkclz.micro.wxmp.bean.entity.WxmpUser;
import com.wkclz.micro.wxmp.bean.req.WxMaterialPageReq;
import com.wkclz.micro.wxmp.bean.req.WxmpConfigCreateReq;
import com.wkclz.micro.wxmp.bean.req.WxmpConfigInfoReq;
import com.wkclz.micro.wxmp.bean.req.WxmpConfigPageReq;
import com.wkclz.micro.wxmp.bean.req.WxmpConfigUpdateReq;
import com.wkclz.micro.wxmp.bean.req.WxmpKfMsgInfoReq;
import com.wkclz.micro.wxmp.bean.req.WxmpKfMsgPageReq;
import com.wkclz.micro.wxmp.bean.req.WxSignReq;
import com.wkclz.micro.wxmp.bean.resp.WxmpConfigPageResp;
import com.wkclz.micro.wxmp.bean.resp.WxmpConfigResp;
import com.wkclz.micro.wxmp.bean.resp.WxmpKfMsgPageResp;
import com.wkclz.micro.wxmp.bean.resp.WxmpKfMsgResp;
import com.wkclz.micro.wxmp.bean.resp.WxmpLoginResp;
import com.wkclz.micro.wxmp.bean.resp.WxUserResp;
import com.wkclz.micro.testsupport.CopyCoverageTestSupport;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * bean 包全量覆盖测试：
 * Dto/Req/Resp 通过 CopyCoverageTestSupport.coverAll 枚举（无手写拷贝方法时为安全空遍历）；
 * 4 个实体的手写 copy/copyIfNotNull 因需覆盖 BaseEntity 父类字段的拷贝行，
 * 在此直接逐方法覆盖（与 micro-points/micro-msg 的 BeanCopyCoverageTest 同一策略）。
 */
class BeanCopyCoverageTest {

    /**
     * bean 包下全部类（entity/dto/req/resp），供 coverAll 空遍历与实例化检查使用
     */
    private static List<Class<?>> allBeanClasses() {
        return List.of(
                // entity
                WxmpConfig.class,
                WxmpKfMsg.class,
                WxmpLoginLog.class,
                WxmpUser.class,
                // dto
                WxMpAppInfo.class,
                // req
                WxMaterialPageReq.class,
                WxmpConfigCreateReq.class,
                WxmpConfigInfoReq.class,
                WxmpConfigPageReq.class,
                WxmpConfigUpdateReq.class,
                WxmpKfMsgInfoReq.class,
                WxmpKfMsgPageReq.class,
                WxSignReq.class,
                // resp
                WxmpConfigPageResp.class,
                WxmpConfigResp.class,
                WxmpKfMsgPageResp.class,
                WxmpKfMsgResp.class,
                WxmpLoginResp.class,
                WxUserResp.class
        );
    }

    @Test
    void shouldEnumerateAllBeanClasses() {
        // 非实体类（无手写 copy 方法）安全遍历；实体类的拷贝断言见下方专项用例
        CopyCoverageTestSupport.coverAll(allBeanClasses().stream()
                .filter(type -> !WxmpConfig.class.equals(type))
                .filter(type -> !WxmpKfMsg.class.equals(type))
                .filter(type -> !WxmpLoginLog.class.equals(type))
                .filter(type -> !WxmpUser.class.equals(type))
                .toList());
    }

    @Test
    void shouldInstantiateAllBeanClasses() throws Exception {
        for (Class<?> type : allBeanClasses()) {
            var ctor = type.getDeclaredConstructor();
            ctor.setAccessible(true);
            assertNotNull(ctor.newInstance(), type.getSimpleName() + " should be instantiable");
        }
    }

    @Test
    void wxmpConfigCopyShouldCoverAllLines() {
        WxmpConfig source = filledConfig();
        WxmpConfig copied = WxmpConfig.copy(source, null);
        assertEquals(source.getId(), copied.getId());
        assertEquals(source.getTenantCode(), copied.getTenantCode());
        assertEquals(source.getAppId(), copied.getAppId());
        assertEquals(source.getAppSecret(), copied.getAppSecret());
        assertEquals(source.getCertPem(), copied.getCertPem());
        assertEquals(source.getKeyPem(), copied.getKeyPem());
        assertEquals(source.getMpToken(), copied.getMpToken());
        assertEquals(source.getAesKey(), copied.getAesKey());
        assertEquals(source.getMpMenuJson(), copied.getMpMenuJson());
        assertEquals(source.getMpTalkReplyMap(), copied.getMpTalkReplyMap());
        assertEquals(source.getWelcomeMsg(), copied.getWelcomeMsg());
        assertEquals(source.getSort(), copied.getSort());
        assertEquals(source.getCreateBy(), copied.getCreateBy());
        assertEquals(source.getUpdateBy(), copied.getUpdateBy());
        assertEquals(source.getRemark(), copied.getRemark());
        assertEquals(source.getVersion(), copied.getVersion());

        WxmpConfig target = new WxmpConfig();
        assertSame(target, WxmpConfig.copy(null, target));

        WxmpConfig incrementalTarget = new WxmpConfig();
        WxmpConfig.copyIfNotNull(filledConfig(), incrementalTarget);
        assertEquals(source.getAppId(), incrementalTarget.getAppId());
        assertEquals(source.getMpMenuJson(), incrementalTarget.getMpMenuJson());
        assertEquals(source.getCreateTime(), incrementalTarget.getCreateTime());
        assertEquals(source.getUpdateTime(), incrementalTarget.getUpdateTime());
        assertEquals(source.getVersion(), incrementalTarget.getVersion());

        WxmpConfig keepTarget = filledConfig();
        WxmpConfig.copyIfNotNull(new WxmpConfig(), keepTarget);
        assertEquals("wx-app-1", keepTarget.getAppId());
    }

    @Test
    void wxmpKfMsgCopyShouldCoverAllLines() {
        WxmpKfMsg source = filledKfMsg();
        WxmpKfMsg copied = WxmpKfMsg.copy(source, null);
        assertEquals(source.getId(), copied.getId());
        assertEquals(source.getTenantCode(), copied.getTenantCode());
        assertEquals(source.getAppId(), copied.getAppId());
        assertEquals(source.getMsgType(), copied.getMsgType());
        assertEquals(source.getFromUser(), copied.getFromUser());
        assertEquals(source.getToUser(), copied.getToUser());
        assertEquals(source.getContent(), copied.getContent());
        assertEquals(source.getMsgId(), copied.getMsgId());
        assertEquals(source.getMsgTime(), copied.getMsgTime());
        assertEquals(source.getSort(), copied.getSort());
        assertEquals(source.getCreateBy(), copied.getCreateBy());
        assertEquals(source.getUpdateBy(), copied.getUpdateBy());
        assertEquals(source.getRemark(), copied.getRemark());
        assertEquals(source.getVersion(), copied.getVersion());

        WxmpKfMsg target = new WxmpKfMsg();
        assertSame(target, WxmpKfMsg.copy(null, target));

        WxmpKfMsg incrementalTarget = new WxmpKfMsg();
        WxmpKfMsg.copyIfNotNull(filledKfMsg(), incrementalTarget);
        assertEquals(source.getAppId(), incrementalTarget.getAppId());
        assertEquals(source.getMsgId(), incrementalTarget.getMsgId());
        assertEquals(source.getMsgTime(), incrementalTarget.getMsgTime());
        assertEquals(source.getCreateTime(), incrementalTarget.getCreateTime());
        assertEquals(source.getVersion(), incrementalTarget.getVersion());

        WxmpKfMsg keepTarget = filledKfMsg();
        WxmpKfMsg.copyIfNotNull(new WxmpKfMsg(), keepTarget);
        assertEquals("text", keepTarget.getMsgType());
    }

    @Test
    void wxmpLoginLogCopyShouldCoverAllLines() {
        WxmpLoginLog source = filledLoginLog();
        WxmpLoginLog copied = WxmpLoginLog.copy(source, null);
        assertEquals(source.getId(), copied.getId());
        assertEquals(source.getUserCode(), copied.getUserCode());
        assertEquals(source.getOpenId(), copied.getOpenId());
        assertEquals(source.getLoginIp(), copied.getLoginIp());
        assertEquals(source.getSort(), copied.getSort());
        assertEquals(source.getCreateBy(), copied.getCreateBy());
        assertEquals(source.getUpdateBy(), copied.getUpdateBy());
        assertEquals(source.getRemark(), copied.getRemark());
        assertEquals(source.getVersion(), copied.getVersion());

        WxmpLoginLog target = new WxmpLoginLog();
        assertSame(target, WxmpLoginLog.copy(null, target));

        WxmpLoginLog incrementalTarget = new WxmpLoginLog();
        WxmpLoginLog.copyIfNotNull(filledLoginLog(), incrementalTarget);
        assertEquals(source.getUserCode(), incrementalTarget.getUserCode());
        assertEquals(source.getLoginIp(), incrementalTarget.getLoginIp());
        assertEquals(source.getCreateTime(), incrementalTarget.getCreateTime());
        assertEquals(source.getVersion(), incrementalTarget.getVersion());

        WxmpLoginLog keepTarget = filledLoginLog();
        WxmpLoginLog.copyIfNotNull(new WxmpLoginLog(), keepTarget);
        assertEquals("U001", keepTarget.getUserCode());
    }

    @Test
    void wxmpUserCopyShouldCoverAllLines() {
        WxmpUser source = filledUser();
        WxmpUser copied = WxmpUser.copy(source, null);
        assertEquals(source.getId(), copied.getId());
        assertEquals(source.getUserCode(), copied.getUserCode());
        assertEquals(source.getNickname(), copied.getNickname());
        assertEquals(source.getAppId(), copied.getAppId());
        assertEquals(source.getOpenId(), copied.getOpenId());
        assertEquals(source.getUnionId(), copied.getUnionId());
        assertEquals(source.getSubscribeStatus(), copied.getSubscribeStatus());
        assertEquals(source.getMobile(), copied.getMobile());
        assertEquals(source.getEmail(), copied.getEmail());
        assertEquals(source.getGender(), copied.getGender());
        assertEquals(source.getAvatar(), copied.getAvatar());
        assertEquals(source.getCountry(), copied.getCountry());
        assertEquals(source.getProvince(), copied.getProvince());
        assertEquals(source.getCity(), copied.getCity());
        assertEquals(source.getPrivilegeList(), copied.getPrivilegeList());
        assertEquals(source.getLoginTimes(), copied.getLoginTimes());
        assertEquals(source.getSort(), copied.getSort());
        assertEquals(source.getCreateBy(), copied.getCreateBy());
        assertEquals(source.getUpdateBy(), copied.getUpdateBy());
        assertEquals(source.getRemark(), copied.getRemark());
        assertEquals(source.getVersion(), copied.getVersion());

        WxmpUser target = new WxmpUser();
        assertSame(target, WxmpUser.copy(null, target));

        WxmpUser incrementalTarget = new WxmpUser();
        WxmpUser.copyIfNotNull(filledUser(), incrementalTarget);
        assertEquals(source.getUserCode(), incrementalTarget.getUserCode());
        assertEquals(source.getOpenId(), incrementalTarget.getOpenId());
        assertEquals(source.getLoginTimes(), incrementalTarget.getLoginTimes());
        assertEquals(source.getCreateTime(), incrementalTarget.getCreateTime());
        assertEquals(source.getVersion(), incrementalTarget.getVersion());

        WxmpUser keepTarget = filledUser();
        WxmpUser.copyIfNotNull(new WxmpUser(), keepTarget);
        assertEquals("openid-1", keepTarget.getOpenId());
    }

    // ---------- 全字段测试数据 ----------

    private WxmpConfig filledConfig() {
        WxmpConfig entity = new WxmpConfig();
        entity.setId(1L);
        entity.setTenantCode("T001");
        entity.setAppId("wx-app-1");
        entity.setAppSecret("secret");
        entity.setCertPem("cert");
        entity.setKeyPem("key");
        entity.setMpToken("token");
        entity.setAesKey("aes");
        entity.setMpMenuJson("{}");
        entity.setMpTalkReplyMap("{}");
        entity.setWelcomeMsg("welcome");
        fillBaseFields(entity);
        return entity;
    }

    private WxmpKfMsg filledKfMsg() {
        WxmpKfMsg entity = new WxmpKfMsg();
        entity.setId(2L);
        entity.setTenantCode("T001");
        entity.setAppId("wx-app-1");
        entity.setMsgType("text");
        entity.setFromUser("openid-1");
        entity.setToUser("gh-1");
        entity.setContent("hello");
        entity.setMsgId(100L);
        entity.setMsgTime(new Date(1767225600000L));
        fillBaseFields(entity);
        return entity;
    }

    private WxmpLoginLog filledLoginLog() {
        WxmpLoginLog entity = new WxmpLoginLog();
        entity.setId(3L);
        entity.setUserCode("U001");
        entity.setOpenId("openid-1");
        entity.setLoginIp("1.2.3.4");
        fillBaseFields(entity);
        return entity;
    }

    private WxmpUser filledUser() {
        WxmpUser entity = new WxmpUser();
        entity.setId(4L);
        entity.setUserCode("U001");
        entity.setNickname("nick");
        entity.setAppId("wx-app-1");
        entity.setOpenId("openid-1");
        entity.setUnionId("union-1");
        entity.setSubscribeStatus(1);
        entity.setMobile("13800000000");
        entity.setEmail("a@b.c");
        entity.setGender(1);
        entity.setAvatar("http://avatar");
        entity.setCountry("CN");
        entity.setProvince("GD");
        entity.setCity("SZ");
        entity.setPrivilegeList("p1,p2");
        entity.setLoginTimes(3);
        fillBaseFields(entity);
        return entity;
    }

    private void fillBaseFields(com.wkclz.core.base.BaseEntity entity) {
        entity.setSort(1);
        entity.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        entity.setCreateBy("admin");
        entity.setUpdateTime(LocalDateTime.of(2026, 1, 2, 0, 0));
        entity.setUpdateBy("ops");
        entity.setRemark("remark");
        entity.setVersion(3);
    }

}
