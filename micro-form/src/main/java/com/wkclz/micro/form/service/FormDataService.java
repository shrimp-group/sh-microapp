package com.wkclz.micro.form.service;

import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.form.bean.dto.FormCacheDto;
import com.wkclz.micro.form.bean.dto.FormDataDto;
import com.wkclz.micro.form.bean.entity.FormData;
import com.wkclz.micro.form.bean.entity.FormField;
import com.wkclz.micro.form.cache.FormCache;
import com.wkclz.micro.form.helper.FieldValidator;
import com.wkclz.micro.form.mapper.FormDataMapper;
import com.wkclz.micro.form.mapper.FormFieldMapper;
import com.wkclz.micro.form.utils.JsonUtils;
import com.wkclz.mybatis.helper.PageQuery;
import com.wkclz.mybatis.service.BaseService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 数据实例服务：客户端提交（绑定提交时刻 PUBLISHED 版本，服务端权威校验 fail-fast）、
 * 管理端分页/详情/逻辑删除
 */

@Slf4j
@Service
public class FormDataService extends BaseService<FormData, FormDataMapper> {

    @Resource
    private FormCache formCache;
    @Resource
    private FormFieldMapper formFieldMapper;

    /**
     * 客户端提交：表单存在且 ENABLED 且有 PUBLISHED 版本（经发布缓存判定，未命中即拒绝），
     * 按 PUBLISHED 版本字段集执行 FieldValidator，通过后 data_json 序列化入库并绑定版本
     */
    public Long submit(String formCode, Map<String, Object> data) {
        log.info("表单数据提交, formCode={}", formCode);
        if (formCode == null || formCode.isBlank()) {
            throw ValidationException.of("表单编码不能为空");
        }
        FormCacheDto cached = formCache.getPublishedForm(formCode);
        if (cached == null) {
            throw ValidationException.of("表单不存在、已停用或无已发布版本: " + formCode);
        }
        String error = FieldValidator.validate(cached.getFields(), data);
        if (error != null) {
            log.warn("表单数据校验未通过, formCode={}, error={}", formCode, error);
            throw ValidationException.of(error);
        }
        FormData entity = new FormData();
        entity.setFormCode(formCode);
        entity.setFormVersion(cached.getVersion());
        entity.setDataJson(JsonUtils.toJson(data == null ? Map.of() : data));
        mapper.insert(entity);
        log.info("表单数据提交成功, id={}, formCode={}, formVersion={}", entity.getId(), formCode, entity.getFormVersion());
        return entity.getId();
    }

    /** 管理端数据分页：formCode 必选，提交时间倒序 */
    public PageData<FormData> getDataPage(FormDataDto dto) {
        if (dto.getFormCode() == null || dto.getFormCode().isBlank()) {
            throw ValidationException.of("表单编码不能为空");
        }
        return PageQuery.page(dto, mapper::selectFormDataList);
    }

    /** 数据详情：数据 + 该版本字段元数据（供前端按 label 渲染） */
    public DataDetail getDataInfo(Long id) {
        log.info("数据详情查询, id={}", id);
        FormData data = selectById(id);
        if (data == null) {
            throw ValidationException.of("数据实例不存在: " + id);
        }
        return new DataDetail(data, getFields(data.getFormCode(), data.getFormVersion()));
    }

    /** 逻辑删除 */
    public Integer removeData(Long id) {
        log.info("数据实例删除, id={}", id);
        return mapper.deleteById(id);
    }

    private List<FormField> getFields(String formCode, Integer formVersion) {
        FormField query = new FormField();
        query.setFormCode(formCode);
        query.setFormVersion(formVersion);
        query.setOrderBy("sort ASC, id ASC");
        return formFieldMapper.selectByEntity(query);
    }

    /**
     * 数据详情载体：数据 + 字段元数据（内部传输对象，Rest 层转换响应）
     */
    public record DataDetail(FormData data, List<FormField> fields) {
    }
}
