package com.wkclz.micro.form.service;

import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.form.bean.entity.FormInfo;
import com.wkclz.micro.form.bean.entity.FormData;
import com.wkclz.micro.form.bean.entity.FormField;
import com.wkclz.micro.form.bean.entity.FormVersion;
import com.wkclz.micro.form.bean.enums.FormStatusEnum;
import com.wkclz.micro.form.bean.enums.VersionStatusEnum;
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

import java.util.List;

/**
 * 表单主表服务：CRUD + 启停。创建自动产生 v1 草稿版本；存在数据实例的表单禁止删除
 */

@Slf4j
@Service
public class FormInfoService extends BaseService<FormInfo, FormInfoMapper> {

    @Resource
    private FormDataMapper formDataMapper;
    @Resource
    private FormFieldMapper formFieldMapper;
    @Resource
    private FormVersionMapper formVersionMapper;

    public PageData<FormInfo> getFormPage(FormInfo form) {
        return PageQuery.page(form, mapper::getFormList);
    }

    /** 客户端分页：仅启用中表单 */
    public PageData<FormInfo> getEnabledFormPage(FormInfo form) {
        return PageQuery.page(form, mapper::getEnabledFormList);
    }

    public FormInfo getFormInfo(Long id) {
        FormInfo form = selectById(id);
        if (form == null) {
            throw ValidationException.of("表单不存在: " + id);
        }
        return form;
    }

    /** 创建表单：form_code 唯一，自动产生 version=1 的 DRAFT 版本，初始状态 ENABLED */
    @Transactional
    public FormInfo create(FormInfo form) {
        log.info("表单创建, formCode={}, formName={}", form.getFormCode(), form.getFormName());
        if (form.getFormCode() == null || form.getFormCode().isBlank()) {
            throw ValidationException.of("表单编码不能为空");
        }
        if (form.getFormName() == null || form.getFormName().isBlank()) {
            throw ValidationException.of("表单名称不能为空");
        }
        FormInfo query = new FormInfo();
        query.setFormCode(form.getFormCode());
        if (selectOneByEntity(query) != null) {
            throw ValidationException.of("表单编码已存在: " + form.getFormCode());
        }
        form.setFormStatus(FormStatusEnum.ENABLED.name());
        form.setCurrentVersion(0);
        mapper.insert(form);

        FormVersion version = new FormVersion();
        version.setFormCode(form.getFormCode());
        version.setFormVersion(1);
        version.setVersionStatus(VersionStatusEnum.DRAFT.name());
        formVersionMapper.insert(version);
        log.info("表单创建成功, id={}, formCode={}, v1 草稿已产生", form.getId(), form.getFormCode());
        return form;
    }

    /** 修改表单：仅改名/启停，表单编码不可变更；启停变更后由调用方广播缓存刷新 */
    public FormInfo update(FormInfo param) {
        log.info("表单修改, id={}, formName={}, formStatus={}", param.getId(), param.getFormName(), param.getFormStatus());
        FormInfo form = selectById(param.getId());
        if (form == null) {
            throw ValidationException.of("表单不存在: " + param.getId());
        }
        if (param.getFormName() != null) {
            form.setFormName(param.getFormName());
        }
        if (param.getFormStatus() != null) {
            checkFormStatus(param.getFormStatus());
            form.setFormStatus(param.getFormStatus());
        }
        // 乐观锁更新（自动 version+1），影响 0 行说明并发修改
        int rows = mapper.updateById(form);
        if (rows == 0) {
            log.warn("表单并发修改被拒, id={}", form.getId());
            throw ValidationException.of("表单正在被其他操作处理，请刷新后重试");
        }
        return form;
    }

    /** 删除表单：任一版本存在数据实例则拒绝；无数据时级联删除字段集与全部版本 */
    @Transactional
    public Integer remove(Long id) {
        log.info("表单删除, id={}", id);
        FormInfo form = selectById(id);
        if (form == null) {
            throw ValidationException.of("表单不存在: " + id);
        }
        FormData dataQuery = new FormData();
        dataQuery.setFormCode(form.getFormCode());
        if (formDataMapper.selectCountByEntity(dataQuery) > 0) {
            throw ValidationException.of("表单已产生数据实例，请先清理数据后再删除");
        }
        FormField fieldQuery = new FormField();
        fieldQuery.setFormCode(form.getFormCode());
        List<Long> fieldIds = formFieldMapper.selectByEntity(fieldQuery).stream().map(FormField::getId).toList();
        if (!fieldIds.isEmpty()) {
            formFieldMapper.deleteByIds(fieldIds);
        }
        FormVersion versionQuery = new FormVersion();
        versionQuery.setFormCode(form.getFormCode());
        List<Long> versionIds = formVersionMapper.selectByEntity(versionQuery).stream().map(FormVersion::getId).toList();
        if (!versionIds.isEmpty()) {
            formVersionMapper.deleteByIds(versionIds);
        }
        return mapper.deleteById(form.getId());
    }

    /** 启用中表单校验（客户端渲染/提交前置）：不存在或已停用统一拒绝 */
    public FormInfo getEnabledForm(String formCode) {
        FormInfo query = new FormInfo();
        query.setFormCode(formCode);
        FormInfo form = selectOneByEntity(query);
        if (form == null || FormStatusEnum.DISABLED.name().equals(form.getFormStatus())) {
            throw ValidationException.of("表单不存在或已停用: " + formCode);
        }
        return form;
    }

    private void checkFormStatus(String formStatus) {
        if (!FormStatusEnum.ENABLED.name().equals(formStatus) && !FormStatusEnum.DISABLED.name().equals(formStatus)) {
            throw ValidationException.of("非法的表单状态: " + formStatus);
        }
    }

}
