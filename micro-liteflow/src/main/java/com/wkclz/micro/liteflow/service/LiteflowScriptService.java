package com.wkclz.micro.liteflow.service;

import com.wkclz.core.base.PageData;
import com.wkclz.core.enums.ResultCode;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.liteflow.mapper.LiteflowScriptMapper;
import com.wkclz.micro.liteflow.bean.entity.LiteflowScript;
import com.wkclz.mybatis.helper.PageQuery;
import com.wkclz.mybatis.service.BaseService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Description Create by shrimp-gen
 * @author wangkaicun
 * @table liteflow_script (liteflow-脚本) 单表服务类，代码重新生成不覆盖. 只建议完成单表的逻辑，或主表为 liteflow_script 的逻辑. 其他逻辑放 custom 中
 */

@Slf4j
@Service
public class LiteflowScriptService extends BaseService<LiteflowScript, LiteflowScriptMapper> {

    public PageData<LiteflowScript> getLiteflowScriptPage(LiteflowScript entity) {
        return PageQuery.page(entity, mapper::getLiteflowScriptList4Page);
    }

    public LiteflowScript create(LiteflowScript entity) {
        log.info("脚本创建, entity={}", entity);
        duplicateCheck(entity);
        mapper.insert(entity);
        return entity;
    }

    public LiteflowScript update(LiteflowScript entity) {
        log.info("脚本修改, entity={}", entity);
        duplicateCheck(entity);
        LiteflowScript oldEntity = selectById(entity.getId());
        if (oldEntity == null) {
            log.error("脚本修改失败, 记录不存在, id={}", entity.getId());
            throw ValidationException.of(ResultCode.RECORD_NOT_EXIST);
        }
        LiteflowScript.copyIfNotNull(entity, oldEntity);
        updateByIdSelective(oldEntity);
        return oldEntity;
    }

    private void duplicateCheck(LiteflowScript entity) {
        // 唯一条件为空，直接通过
        if (true) {
            return;
        }

        // 唯一条件不为空，请设置唯一条件
        LiteflowScript param = new LiteflowScript();
        // 唯一条件
        param = selectOneByEntity(param);
        if (param == null) {
            return;
        }
        if (param.getId().equals(entity.getId())) {
            return;
        }
        // 查到有值，为新增或 id 不一样场景，为数据重复
        throw ValidationException.of(ResultCode.RECORD_DUPLICATE);
    }

}

