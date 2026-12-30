package com.wkclz.micro.form.mapper;

import com.wkclz.micro.form.bean.entity.FormVersion;
import com.wkclz.mybatis.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 表单版本表（form_version）Mapper。状态流转均为带 version_status 前置条件的
 * CAS 更新，行级并发安全由状态条件保证
 */

@Mapper
public interface FormVersionMapper extends BaseMapper<FormVersion> {

    /** 管理端版本分页：按 formCode 过滤，业务版本号倒序 */
    List<FormVersion> getFormVersionList(FormVersion formVersion);

    /** 发布草稿：DRAFT → PUBLISHED 并记录发布人/时间，返回影响行数 */
    int publishDraft(FormVersion formVersion);

    /** 归档发布版本：PUBLISHED → ARCHIVED（保留原发布人/时间），返回影响行数 */
    int archivePublished(@Param("formCode") String formCode);

    /** 删除草稿：仅 DRAFT 可逻辑删除，返回影响行数 */
    int removeDraftById(@Param("id") Long id);

}
