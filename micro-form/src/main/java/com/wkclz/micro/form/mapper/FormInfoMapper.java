package com.wkclz.micro.form.mapper;

import com.wkclz.micro.form.bean.entity.FormInfo;
import com.wkclz.micro.form.bean.entity.FormVersion;
import com.wkclz.mybatis.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 表单主表（form_info）Mapper
 */

@Mapper
public interface FormInfoMapper extends BaseMapper<FormInfo> {

    /** 管理端分页：formCode 精确 + formName 模糊 */
    List<FormInfo> getFormList(FormInfo form);

    /** 客户端分页：仅启用中表单，formName 模糊 */
    List<FormInfo> getEnabledFormList(FormInfo form);

    /** 缓存装载：启用中表单的当前 PUBLISHED 版本（formCode + formVersion） */
    List<FormVersion> getPublished4Cache();

}
