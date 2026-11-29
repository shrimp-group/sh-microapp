package com.wkclz.micro.msg.bean;

import com.wkclz.micro.msg.bean.dto.MsgNotificationDto;
import com.wkclz.micro.msg.bean.dto.MsgTemplateDto;
import com.wkclz.micro.msg.bean.dto.MsgUserRecordDto;
import com.wkclz.micro.msg.bean.dto.MsgUserSettingsDto;
import com.wkclz.micro.msg.bean.entity.MsgNotification;
import com.wkclz.micro.msg.bean.entity.MsgTemplate;
import com.wkclz.micro.msg.bean.entity.MsgUserRecord;
import com.wkclz.micro.msg.bean.entity.MsgUserSettings;
import com.wkclz.micro.msg.bean.req.MsgNotificationInfoReq;
import com.wkclz.micro.msg.bean.req.MsgNotificationPageReq;
import com.wkclz.micro.msg.bean.req.MsgNotificationRecordPageReq;
import com.wkclz.micro.msg.bean.req.MsgNotificationSentReq;
import com.wkclz.micro.msg.bean.req.MsgTemplateCreateReq;
import com.wkclz.micro.msg.bean.req.MsgTemplateInfoReq;
import com.wkclz.micro.msg.bean.req.MsgTemplatePageReq;
import com.wkclz.micro.msg.bean.req.MsgTemplateUpdateReq;
import com.wkclz.micro.msg.bean.req.MsgUserRecordInfoReq;
import com.wkclz.micro.msg.bean.req.MsgUserRecordListReq;
import com.wkclz.micro.msg.bean.req.MsgUserRecordPageReq;
import com.wkclz.micro.msg.bean.req.MsgUserRecordReadedReq;
import com.wkclz.micro.msg.bean.req.MsgUserSettingsSaveReq;
import com.wkclz.micro.msg.bean.resp.MsgNotificationPageResp;
import com.wkclz.micro.msg.bean.resp.MsgNotificationRecordPageResp;
import com.wkclz.micro.msg.bean.resp.MsgNotificationResp;
import com.wkclz.micro.msg.bean.resp.MsgTemplatePageResp;
import com.wkclz.micro.msg.bean.resp.MsgTemplateResp;
import com.wkclz.micro.msg.bean.resp.MsgUserRecordPageResp;
import com.wkclz.micro.msg.bean.resp.MsgUserRecordResp;
import com.wkclz.micro.msg.bean.resp.MsgUserSettingsResp;
import com.wkclz.micro.testsupport.CopyCoverageTestSupport;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * bean 包全量覆盖测试：
 * Dto/Req/Resp 通过 CopyCoverageTestSupport.coverAll 枚举（无手写拷贝方法时为安全空遍历）；
 * 4 个实体的手写 copy/copyIfNotNull 因需覆盖 BaseEntity 父类字段的拷贝行，
 * 在此直接逐方法覆盖（与 micro-points 的 BeanCopyCoverageTest 同一策略）。
 */
class BeanCopyCoverageTest {

    /**
     * bean 包下全部类（entity/dto/req/resp），供 coverAll 空遍历与实例化检查使用
     */
    private static List<Class<?>> allBeanClasses() {
        return List.of(
                // entity
                MsgNotification.class,
                MsgTemplate.class,
                MsgUserRecord.class,
                MsgUserSettings.class,
                // dto
                MsgNotificationDto.class,
                MsgTemplateDto.class,
                MsgUserRecordDto.class,
                MsgUserSettingsDto.class,
                // req
                MsgNotificationInfoReq.class,
                MsgNotificationPageReq.class,
                MsgNotificationRecordPageReq.class,
                MsgNotificationSentReq.class,
                MsgTemplateCreateReq.class,
                MsgTemplateInfoReq.class,
                MsgTemplatePageReq.class,
                MsgTemplateUpdateReq.class,
                MsgUserRecordInfoReq.class,
                MsgUserRecordListReq.class,
                MsgUserRecordPageReq.class,
                MsgUserRecordReadedReq.class,
                MsgUserSettingsSaveReq.class,
                // resp
                MsgNotificationPageResp.class,
                MsgNotificationRecordPageResp.class,
                MsgNotificationResp.class,
                MsgTemplatePageResp.class,
                MsgTemplateResp.class,
                MsgUserRecordPageResp.class,
                MsgUserRecordResp.class,
                MsgUserSettingsResp.class
        );
    }

    @Test
    void shouldEnumerateAllBeanClasses() {
        // 非实体类（无手写 copy 方法）安全遍历；实体类的拷贝断言见下方专项用例
        CopyCoverageTestSupport.coverAll(allBeanClasses().stream()
                .filter(type -> !MsgNotification.class.equals(type))
                .filter(type -> !MsgTemplate.class.equals(type))
                .filter(type -> !MsgUserRecord.class.equals(type))
                .filter(type -> !MsgUserSettings.class.equals(type))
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
    void notificationCopyShouldCoverAllLines() {
        MsgNotification source = filledNotification();
        MsgNotification copied = MsgNotification.copy(source, null);
        assertEquals(source.getId(), copied.getId());
        assertEquals(source.getNoticeNo(), copied.getNoticeNo());
        assertEquals(source.getTitle(), copied.getTitle());
        assertEquals(source.getContent(), copied.getContent());
        assertEquals(source.getExtUrl(), copied.getExtUrl());
        assertEquals(source.getSort(), copied.getSort());
        assertEquals(source.getVersion(), copied.getVersion());

        MsgNotification target = new MsgNotification();
        assertSame(target, MsgNotification.copy(null, target));

        MsgNotification incrementalTarget = new MsgNotification();
        MsgNotification.copyIfNotNull(filledNotification(), incrementalTarget);
        assertEquals(source.getNoticeNo(), incrementalTarget.getNoticeNo());
        assertEquals(source.getUserCode(), incrementalTarget.getUserCode());
        assertEquals(source.getCreateTime(), incrementalTarget.getCreateTime());
        assertEquals(source.getUpdateBy(), incrementalTarget.getUpdateBy());
        assertEquals(source.getRemark(), incrementalTarget.getRemark());

        MsgNotification keepTarget = filledNotification();
        MsgNotification.copyIfNotNull(new MsgNotification(), keepTarget);
        assertEquals("N1", keepTarget.getNoticeNo());
    }

    @Test
    void templateCopyShouldCoverAllLines() {
        MsgTemplate source = filledTemplate();
        MsgTemplate copied = MsgTemplate.copy(source, null);
        assertEquals(source.getId(), copied.getId());
        assertEquals(source.getTemplateCode(), copied.getTemplateCode());
        assertEquals(source.getTemplateName(), copied.getTemplateName());
        assertEquals(source.getTitle(), copied.getTitle());
        assertEquals(source.getContent(), copied.getContent());
        assertEquals(source.getCreateBy(), copied.getCreateBy());
        assertEquals(source.getUpdateTime(), copied.getUpdateTime());

        MsgTemplate target = new MsgTemplate();
        assertSame(target, MsgTemplate.copy(null, target));

        MsgTemplate incrementalTarget = new MsgTemplate();
        MsgTemplate.copyIfNotNull(filledTemplate(), incrementalTarget);
        assertEquals(source.getTemplateCode(), incrementalTarget.getTemplateCode());
        assertEquals(source.getSort(), incrementalTarget.getSort());
        assertEquals(source.getCreateTime(), incrementalTarget.getCreateTime());
        assertEquals(source.getRemark(), incrementalTarget.getRemark());
        assertEquals(source.getVersion(), incrementalTarget.getVersion());

        MsgTemplate keepTarget = filledTemplate();
        MsgTemplate.copyIfNotNull(new MsgTemplate(), keepTarget);
        assertEquals("T1", keepTarget.getTemplateCode());
    }

    @Test
    void userRecordCopyShouldCoverAllLines() {
        MsgUserRecord source = filledUserRecord();
        MsgUserRecord copied = MsgUserRecord.copy(source, null);
        assertEquals(source.getId(), copied.getId());
        assertEquals(source.getUserCode(), copied.getUserCode());
        assertEquals(source.getNoticeNo(), copied.getNoticeNo());
        assertEquals(source.getReadStatus(), copied.getReadStatus());
        assertEquals(source.getReadTime(), copied.getReadTime());
        assertEquals(source.getShowTimes(), copied.getShowTimes());
        assertEquals(source.getSort(), copied.getSort());

        MsgUserRecord target = new MsgUserRecord();
        assertSame(target, MsgUserRecord.copy(null, target));

        MsgUserRecord incrementalTarget = new MsgUserRecord();
        MsgUserRecord.copyIfNotNull(filledUserRecord(), incrementalTarget);
        assertEquals(source.getNoticeNo(), incrementalTarget.getNoticeNo());
        assertEquals(source.getReadTime(), incrementalTarget.getReadTime());
        assertEquals(source.getShowTimes(), incrementalTarget.getShowTimes());
        assertEquals(source.getUpdateBy(), incrementalTarget.getUpdateBy());
        assertEquals(source.getVersion(), incrementalTarget.getVersion());

        MsgUserRecord keepTarget = filledUserRecord();
        MsgUserRecord.copyIfNotNull(new MsgUserRecord(), keepTarget);
        assertEquals("R1", keepTarget.getNoticeNo());
    }

    @Test
    void userSettingsCopyShouldCoverAllLines() {
        MsgUserSettings source = filledUserSettings();
        MsgUserSettings copied = MsgUserSettings.copy(source, null);
        assertEquals(source.getId(), copied.getId());
        assertEquals(source.getUserCode(), copied.getUserCode());
        assertEquals(source.getNotifyEvent(), copied.getNotifyEvent());
        assertEquals(source.getNotifySystem(), copied.getNotifySystem());
        assertEquals(source.getCreateBy(), copied.getCreateBy());
        assertEquals(source.getRemark(), copied.getRemark());

        MsgUserSettings target = new MsgUserSettings();
        assertSame(target, MsgUserSettings.copy(null, target));

        MsgUserSettings incrementalTarget = new MsgUserSettings();
        MsgUserSettings.copyIfNotNull(filledUserSettings(), incrementalTarget);
        assertEquals(source.getNotifyEvent(), incrementalTarget.getNotifyEvent());
        assertEquals(source.getNotifySystem(), incrementalTarget.getNotifySystem());
        assertEquals(source.getSort(), incrementalTarget.getSort());
        assertEquals(source.getUpdateTime(), incrementalTarget.getUpdateTime());
        assertEquals(source.getVersion(), incrementalTarget.getVersion());

        MsgUserSettings keepTarget = filledUserSettings();
        MsgUserSettings.copyIfNotNull(new MsgUserSettings(), keepTarget);
        assertEquals("{}", keepTarget.getNotifyEvent());
    }

    // ---------- 全字段测试数据 ----------

    private MsgNotification filledNotification() {
        MsgNotification entity = new MsgNotification();
        entity.setId(1L);
        entity.setNoticeNo("N1");
        entity.setUserCode("U001");
        entity.setTitle("title");
        entity.setContent("content");
        entity.setExtUrl("https://example.com");
        fillBaseFields(entity);
        return entity;
    }

    private MsgTemplate filledTemplate() {
        MsgTemplate entity = new MsgTemplate();
        entity.setId(2L);
        entity.setTemplateCode("T1");
        entity.setTemplateName("name");
        entity.setTitle("title");
        entity.setContent("content");
        fillBaseFields(entity);
        return entity;
    }

    private MsgUserRecord filledUserRecord() {
        MsgUserRecord entity = new MsgUserRecord();
        entity.setId(3L);
        entity.setUserCode("U001");
        entity.setNoticeNo("R1");
        entity.setReadStatus(0);
        entity.setReadTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        entity.setShowTimes(1);
        fillBaseFields(entity);
        return entity;
    }

    private MsgUserSettings filledUserSettings() {
        MsgUserSettings entity = new MsgUserSettings();
        entity.setId(4L);
        entity.setUserCode("U001");
        entity.setNotifyEvent("{}");
        entity.setNotifySystem("{}");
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
