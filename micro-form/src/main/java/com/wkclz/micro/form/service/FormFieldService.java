package com.wkclz.micro.form.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.form.bean.entity.FormField;
import com.wkclz.micro.form.bean.entity.FormVersion;
import com.wkclz.micro.form.bean.enums.VersionStatusEnum;
import com.wkclz.micro.form.mapper.FormFieldMapper;
import com.wkclz.micro.form.mapper.FormVersionMapper;
import com.wkclz.mybatis.service.BaseService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 字段集服务：整版替换式保存与按版本查询。仅 DRAFT 版本可写；
 * field_code 组内唯一；DRAFT 保存不影响发布缓存，无需广播刷新
 */

@Slf4j
@Service
public class FormFieldService extends BaseService<FormField, FormFieldMapper> {

    @Resource
    private FormVersionMapper formVersionMapper;

    /** 按版本查询字段集（按 sort 排序） */
    public List<FormField> getFields(String formCode, Integer formVersion) {
        FormField query = new FormField();
        query.setFormCode(formCode);
        query.setFormVersion(formVersion);
        query.setOrderBy("sort ASC, id ASC");
        return mapper.selectByEntity(query);
    }

    /** 整版保存：事务内全量替换该版本字段（含 sort），field_code 组内唯一 */
    @Transactional
    public List<FormField> saveFields(String formCode, Integer formVersion, List<FormField> fields) {
        log.info("字段集整版保存, formCode={}, formVersion={}", formCode, formVersion);
        if (formCode == null || formCode.isBlank()) {
            throw ValidationException.of("表单编码不能为空");
        }
        if (formVersion == null) {
            throw ValidationException.of("版本号不能为空");
        }
        if (fields == null) {
            throw ValidationException.of("字段集不能为空");
        }
        FormVersion versionQuery = new FormVersion();
        versionQuery.setFormCode(formCode);
        versionQuery.setFormVersion(formVersion);
        FormVersion version = formVersionMapper.selectOneByEntity(versionQuery);
        if (version == null) {
            throw ValidationException.of("版本不存在: " + formCode + " v" + formVersion);
        }
        if (!VersionStatusEnum.DRAFT.name().equals(version.getVersionStatus())) {
            throw ValidationException.of("已发布版本内容不可修改，请开新草稿编辑");
        }
        checkFieldCodes(fields);

        // 全量替换：先删后批插
        List<Long> oldIds = getFields(formCode, formVersion).stream().map(FormField::getId).toList();
        if (!oldIds.isEmpty()) {
            mapper.deleteByIds(oldIds);
        }
        for (FormField field : fields) {
            field.setFormCode(formCode);
            field.setFormVersion(formVersion);
        }
        if (!fields.isEmpty()) {
            mapper.insertBatch(fields);
        }
        log.info("字段集保存成功, formCode={}, formVersion={}, count={}", formCode, formVersion, fields.size());
        return fields;
    }

    /** field_code 组内唯一 + 非空校验 */
    private void checkFieldCodes(List<FormField> fields) {
        Set<String> fieldCodes = new HashSet<>();
        for (FormField field : fields) {
            if (field.getFieldCode() == null || field.getFieldCode().isBlank()) {
                throw ValidationException.of("字段编码不能为空");
            }
            if (!fieldCodes.add(field.getFieldCode())) {
                throw ValidationException.of("字段编码重复: " + field.getFieldCode());
            }
        }
    }

}
