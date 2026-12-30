package com.wkclz.micro.form.service;

import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.form.bean.entity.FormInfo;
import com.wkclz.micro.form.bean.entity.FormData;
import com.wkclz.micro.form.bean.entity.FormField;
import com.wkclz.micro.form.bean.entity.FormVersion;
import com.wkclz.micro.form.bean.enums.VersionStatusEnum;
import com.wkclz.micro.form.cache.FormCache;
import com.wkclz.micro.form.mapper.FormDataMapper;
import com.wkclz.micro.form.mapper.FormFieldMapper;
import com.wkclz.micro.form.mapper.FormInfoMapper;
import com.wkclz.micro.form.mapper.FormVersionMapper;
import com.wkclz.mybatis.helper.PageQuery;
import com.wkclz.mybatis.service.BaseService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 版本状态机服务：DRAFT / PUBLISHED / ARCHIVED。
 * 仅 DRAFT 可发布可删除；发布前置校验字段数≥1 且 field_code 唯一；
 * 发布后旧 PUBLISHED 转 ARCHIVED、主表 current_version 更新并广播缓存刷新
 */

@Slf4j
@Service
public class FormVersionService extends BaseService<FormVersion, FormVersionMapper> {

    @Resource
    private FormCache formCache;
    @Resource
    private FormInfoMapper formInfoMapper;
    @Resource
    private FormDataMapper formDataMapper;
    @Resource
    private FormFieldMapper formFieldMapper;

    public PageData<FormVersion> getVersionPage(FormVersion formVersion) {
        return PageQuery.page(formVersion, mapper::getFormVersionList);
    }

    /** 版本详情：返回版本 + 字段集（按 sort 排序），历史版本查看共用 */
    public VersionInfo getVersionInfo(Long id) {
        log.info("版本详情查询, id={}", id);
        FormVersion version = selectById(id);
        if (version == null) {
            throw ValidationException.of("版本不存在: " + id);
        }
        return new VersionInfo(version, getFields(version.getFormCode(), version.getFormVersion()));
    }

    /** 开新草稿：同一表单同时仅一个 DRAFT，新版本号 = 该表单 max(version)+1 */
    @Transactional
    public FormVersion createDraft(String formCode) {
        log.info("开新草稿, formCode={}", formCode);
        if (formCode == null || formCode.isBlank()) {
            throw ValidationException.of("表单编码不能为空");
        }
        FormInfo formQuery = new FormInfo();
        formQuery.setFormCode(formCode);
        FormInfo form = formInfoMapper.selectOneByEntity(formQuery);
        if (form == null) {
            throw ValidationException.of("表单不存在: " + formCode);
        }
        List<FormVersion> versions = selectByEntity(entityQuery(formCode));
        if (versions.stream().anyMatch(v -> VersionStatusEnum.DRAFT.name().equals(v.getVersionStatus()))) {
            throw ValidationException.of("已有草稿版本，请先编辑或发布现有草稿");
        }
        int maxVersion = versions.stream().mapToInt(FormVersion::getFormVersion).max().orElse(0);

        FormVersion draft = new FormVersion();
        draft.setFormCode(formCode);
        draft.setFormVersion(maxVersion + 1);
        draft.setVersionStatus(VersionStatusEnum.DRAFT.name());
        mapper.insert(draft);
        log.info("新草稿创建成功, id={}, formCode={}, formVersion={}", draft.getId(), formCode, draft.getFormVersion());
        return draft;
    }

    /**
     * 发布：前置校验（字段数≥1、field_code 无重复）→ DRAFT CAS 转 PUBLISHED 并记发布人/时间 →
     * 旧 PUBLISHED 转 ARCHIVED → 主表 current_version 更新 → 广播缓存刷新
     */
    @Transactional
    public FormVersion publish(Long id) {
        log.info("发布版本, id={}", id);
        FormVersion version = selectById(id);
        if (version == null) {
            throw ValidationException.of("版本不存在: " + id);
        }
        List<FormField> fields = getFields(version.getFormCode(), version.getFormVersion());
        if (fields.isEmpty()) {
            throw ValidationException.of("字段集为空，无法发布");
        }
        Set<String> fieldCodes = new HashSet<>();
        for (FormField field : fields) {
            if (!fieldCodes.add(field.getFieldCode())) {
                throw ValidationException.of("字段编码重复: " + field.getFieldCode());
            }
        }

        version.setPublishTime(LocalDateTime.now());
        version.setPublishBy(IdentityContext.getUsername());
        // CAS：仅 DRAFT 可发布，0 行说明状态已被并发流转
        if (mapper.publishDraft(version) == 0) {
            log.warn("发布被拒（非 DRAFT 或并发流转）, id={}", id);
            throw ValidationException.of("仅 DRAFT 版本可发布");
        }
        mapper.archivePublished(version.getFormCode());

        FormInfo formQuery = new FormInfo();
        formQuery.setFormCode(version.getFormCode());
        FormInfo form = formInfoMapper.selectOneByEntity(formQuery);
        if (form == null) {
            throw ValidationException.of("表单不存在: " + version.getFormCode());
        }
        form.setCurrentVersion(version.getFormVersion());
        formInfoMapper.updateById(form);

        formCache.clearCache();
        log.info("版本发布成功, formCode={}, formVersion={}", version.getFormCode(), version.getFormVersion());
        return version;
    }

    /** 删除版本：仅 DRAFT 可删，且存在数据实例的版本禁止删除 */
    @Transactional
    public Integer remove(Long id) {
        log.info("版本删除, id={}", id);
        FormVersion version = selectById(id);
        if (version == null) {
            throw ValidationException.of("版本不存在: " + id);
        }
        FormData dataQuery = new FormData();
        dataQuery.setFormCode(version.getFormCode());
        dataQuery.setFormVersion(version.getFormVersion());
        if (formDataMapper.selectCountByEntity(dataQuery) > 0) {
            throw ValidationException.of("该版本已产生数据实例，禁止删除");
        }
        // CAS：仅 DRAFT 可删，0 行说明状态已被并发流转
        if (mapper.removeDraftById(id) == 0) {
            log.warn("版本删除被拒（非 DRAFT 或并发流转）, id={}", id);
            throw ValidationException.of("仅 DRAFT 版本可删除");
        }
        List<Long> fieldIds = getFields(version.getFormCode(), version.getFormVersion()).stream().map(FormField::getId).toList();
        if (!fieldIds.isEmpty()) {
            formFieldMapper.deleteByIds(fieldIds);
        }
        return 1;
    }

    private List<FormField> getFields(String formCode, Integer formVersion) {
        FormField query = new FormField();
        query.setFormCode(formCode);
        query.setFormVersion(formVersion);
        query.setOrderBy("sort ASC, id ASC");
        return formFieldMapper.selectByEntity(query);
    }

    private FormVersion entityQuery(String formCode) {
        FormVersion query = new FormVersion();
        query.setFormCode(formCode);
        return query;
    }

    /**
     * 版本详情载体：版本 + 字段集（内部传输对象，Rest 层转换响应）
     */
    public record VersionInfo(FormVersion version, List<FormField> fields) {
    }
}
