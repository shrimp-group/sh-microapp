package com.wkclz.micro.form.bean.dto;

import com.wkclz.micro.form.bean.entity.FormField;
import lombok.Data;

import java.util.List;

/**
 * FormCache 缓存值对象：form_code → 当前 PUBLISHED 版本号 + 字段集快照
 */

@Data
public class FormCacheDto {

    /**
     * 当前 PUBLISHED 业务版本号
     */
    private Integer version;

    /**
     * 该版本字段集（按 sort 排序）
     */
    private List<FormField> fields;

}
