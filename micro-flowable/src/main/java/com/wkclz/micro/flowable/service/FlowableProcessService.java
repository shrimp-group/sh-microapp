package com.wkclz.micro.flowable.service;

import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.flowable.bean.entity.FlowableProcess;
import com.wkclz.micro.flowable.bean.req.ProcessPageReq;
import com.wkclz.micro.flowable.bean.resp.ProcessPageResp;
import com.wkclz.micro.flowable.mapper.FlowableProcessMapper;
import com.wkclz.mybatis.helper.PageQuery;
import com.wkclz.mybatis.service.BaseService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
public class FlowableProcessService extends BaseService<FlowableProcess, FlowableProcessMapper> {

    /** process 标签（兼容 bpmn:/bpmn2: 等命名空间前缀与自闭合写法） */
    private static final Pattern PROCESS_TAG_PATTERN =
            Pattern.compile("<(?:[A-Za-z][\\w.-]*:)?process\\b[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern PROCESS_ID_PATTERN = Pattern.compile("(\\bid=\")([^\"]*)(\")");
    private static final Pattern PROCESS_NAME_PATTERN = Pattern.compile("(\\bname=\")([^\"]*)(\")");

    public PageData<ProcessPageResp> getProcessPage(ProcessPageReq req) {
        return PageQuery.page(req, mapper::getProcessPage);
    }

    // 按流程编码查询流程，processCode 为空返回 null
    public FlowableProcess selectByProcessCode(String processCode) {
        if (processCode == null || processCode.isEmpty()) {
            return null;
        }
        FlowableProcess param = new FlowableProcess();
        param.setProcessCode(processCode);
        return selectOneByEntity(param);
    }

    /**
     * BPMN process id/name 归一化为流程表设置（processCode/processName）：
     * 保存（创建/修改）时统一改写，引擎 definition key/name 由入库 XML process id/name 决定，
     * 保证全链路以流程表为准；改名未重传 XML 时对存量 XML 重入（幂等）；节点元素（userTask 等）id 不受影响。
     */
    public String normalizeProcess(String xmlContent, String processCode, String processName) {
        log.info("归一化 BPMN process id/name: processCode={}, processName={}", processCode, processName);
        if (xmlContent == null || xmlContent.isEmpty()) {
            log.warn("BPMN XML 为空: processCode={}", processCode);
            throw ValidationException.of("BPMN XML 内容为空");
        }
        Matcher tagMatcher = PROCESS_TAG_PATTERN.matcher(xmlContent);
        if (!tagMatcher.find()) {
            log.warn("BPMN XML 缺少 process 节点: processCode={}", processCode);
            throw ValidationException.of("BPMN XML 缺少 process 节点");
        }
        String tag = tagMatcher.group();

        // id 改写为 processCode
        Matcher idMatcher = PROCESS_ID_PATTERN.matcher(tag);
        if (!idMatcher.find()) {
            log.warn("BPMN process 节点缺少 id 属性: processCode={}", processCode);
            throw ValidationException.of("BPMN process 节点缺少 id 属性");
        }
        String newTag = tag.substring(0, idMatcher.start(2)) + processCode + tag.substring(idMatcher.end(2));

        // name 改写为 processName，无该属性时补插在 id 之后
        String safeName = processName == null ? "" : processName.replace("\"", "&quot;");
        Matcher nameMatcher = PROCESS_NAME_PATTERN.matcher(newTag);
        if (nameMatcher.find()) {
            newTag = newTag.substring(0, nameMatcher.start(2)) + safeName + newTag.substring(nameMatcher.end(2));
        } else {
            Matcher idAgain = PROCESS_ID_PATTERN.matcher(newTag);
            idAgain.find();
            int insertAt = idAgain.end(3);
            newTag = newTag.substring(0, insertAt) + " name=\"" + safeName + "\"" + newTag.substring(insertAt);
        }
        return xmlContent.substring(0, tagMatcher.start()) + newTag + xmlContent.substring(tagMatcher.end());
    }

    /** definitions 标签（兼容 bpmn:/bpmn2: 等命名空间前缀） */
    private static final Pattern DEFINITIONS_TAG_PATTERN =
            Pattern.compile("<(?:[A-Za-z][\\w.-]*:)?definitions\\b[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern DEFINITIONS_NAME_PATTERN =
            Pattern.compile("<(?:[A-Za-z][\\w.-]*:)?definitions\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern TARGET_NAMESPACE_PATTERN = Pattern.compile("(\\btargetNamespace=\")([^\"]*)(\")");

    /**
     * 部署前将分类编码写入 definitions targetNamespace：
     * 引擎解析 BPMN 时 ProcessDefinition.category 固定取自 targetNamespace（DeploymentBuilder.category 仅写部署表），
     * 改写后流程定义查询/分类过滤与流程分类一致；仅改写部署副本，不回写版本表（分类单一事实源为流程表 category 列）；
     * 分类为空时原样返回（保持原命名空间）；重复调用幂等。
     */
    public String normalizeCategory(String xmlContent, String category) {
        if (xmlContent == null || xmlContent.isEmpty() || category == null || category.isEmpty()) {
            log.info("分类为空或 XML 为空，跳过 targetNamespace 改写");
            return xmlContent;
        }
        log.info("改写 BPMN targetNamespace 为分类编码: category={}", category);
        Matcher tagMatcher = DEFINITIONS_TAG_PATTERN.matcher(xmlContent);
        if (!tagMatcher.find()) {
            log.warn("BPMN XML 缺少 definitions 节点: category={}", category);
            throw ValidationException.of("BPMN XML 缺少 definitions 节点");
        }
        String tag = tagMatcher.group();
        String safeCategory = category.replace("\"", "&quot;");
        String newTag;
        Matcher nsMatcher = TARGET_NAMESPACE_PATTERN.matcher(tag);
        if (nsMatcher.find()) {
            newTag = tag.substring(0, nsMatcher.start(2)) + safeCategory + tag.substring(nsMatcher.end(2));
        } else {
            // 无 targetNamespace 属性时补插在 definitions 标签名后
            Matcher nameMatcher = DEFINITIONS_NAME_PATTERN.matcher(tag);
            nameMatcher.find();
            int insertAt = nameMatcher.end();
            newTag = tag.substring(0, insertAt) + " targetNamespace=\"" + safeCategory + "\"" + tag.substring(insertAt);
        }
        return xmlContent.substring(0, tagMatcher.start()) + newTag + xmlContent.substring(tagMatcher.end());
    }
}
