package com.wkclz.micro.form.mapper;

import com.wkclz.micro.form.bean.entity.FormField;
import com.wkclz.mybatis.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 表单字段表（form_field）Mapper
 */

@Mapper
public interface FormFieldMapper extends BaseMapper<FormField> {

    /** 缓存装载：全部 PUBLISHED 版本的字段集（按 sort 排序） */
    List<FormField> getPublished4Cache();

}
