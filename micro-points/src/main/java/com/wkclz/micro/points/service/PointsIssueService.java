package com.wkclz.micro.points.service;

import com.alibaba.fastjson2.JSON;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.points.PointsConstants;
import com.wkclz.micro.points.bean.entity.PointsEarnRecord;
import com.wkclz.micro.points.bean.entity.PointsWallet;
import com.wkclz.micro.points.bean.enums.PointsSourceType;
import com.wkclz.micro.points.bean.req.PointsIssueReq;
import com.wkclz.micro.points.bean.resp.PointsIssueResp;
import com.wkclz.micro.points.helper.PointsIdempotentHelper;
import com.wkclz.micro.points.helper.PointsLockHelper;
import com.wkclz.micro.points.mapper.PointsEarnRecordMapper;
import com.wkclz.redis.helper.RedisIdGenerator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 积分发放服务
 * <p>
 * 业务方发放（pointSourceType=ISSUANCE）与管理员手动发放（pointSourceType=ADMIN_ISSUE）共用本服务。
 * 流程：幂等检测 → 用户锁 → 事务（写获取流水 + 钱包累加）。
 * <p>
 * 事务与锁的顺序：幂等(外) → 锁(中) → 事务(内)。
 * 由于 @Transactional 在同类自调用时不生效，采用 {@link TransactionTemplate} 编程式事务包裹 doIssue。
 *
 * @see PointsIdempotentHelper
 * @see PointsLockHelper
 */
@Slf4j
@Service
public class PointsIssueService {

    /** 流水号前缀 */
    private static final String FLOW_NO_PREFIX = "PI";

    /** 默认到期时间解析格式（与 DB 默认值口径一致） */
    private static final DateTimeFormatter DEFAULT_EXPIRE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Autowired
    private PointsWalletService walletService;
    @Autowired
    private PointsEarnRecordMapper earnRecordMapper;
    @Autowired
    private PointsIdempotentHelper idempotentHelper;
    @Autowired
    private PointsLockHelper lockHelper;
    @Autowired
    private RedisIdGenerator redisIdGenerator;
    @Autowired
    private TransactionTemplate transactionTemplate;

    /**
     * 发放积分。
     * <p>
     * 同一 sourceNo 重复调用只生效一次（幂等键 {ISSUE|ADMIN_ISSUE}:sourceNo）。
     * 入参 points 超两位小数时按 HALF_UP 归一为两位。
     *
     * @param req 发放入参
     * @return 发放结果（flowNo/points/availablePoints/totalEarnedPoints）
     */
    public PointsIssueResp issuePoints(PointsIssueReq req) {
        log.info("积分发放开始, userCode={}, points={}, sourceNo={}, pointSourceType={}",
                req.getUserCode(), req.getPoints(), req.getSourceNo(), req.getPointSourceType());

        // 1. 参数校验
        validate(req);

        // 入参超两位小数时按 HALF_UP 归一为两位（与 DB decimal(12,2) 舍入一致）
        req.setPoints(req.getPoints().setScale(2, RoundingMode.HALF_UP));
        log.info("积分发放入参精度归一, userCode={}, points={}", req.getUserCode(), req.getPoints());

        // 2. 解析来源类型与幂等业务类型
        PointsSourceType sourceType = parseSourceType(req.getPointSourceType());
        PointsIdempotentHelper.IdempotentBizType bizType =
                (sourceType == PointsSourceType.ADMIN_ISSUE)
                        ? PointsIdempotentHelper.IdempotentBizType.ADMIN_ISSUE
                        : PointsIdempotentHelper.IdempotentBizType.ISSUE;

        // 3. 幂等检测
        PointsIdempotentHelper.IdempotentResult idem = idempotentHelper.tryIdempotent(bizType, req.getSourceNo());
        if (idem.isHit()) {
            log.info("积分发放幂等命中, bizType={}, sourceNo={}", bizType, req.getSourceNo());
            return JSON.parseObject(idem.getCachedResult(), PointsIssueResp.class);
        }
        if (!idempotentHelper.markProcessing(bizType, req.getSourceNo())) {
            log.info("积分发放处理中, bizType={}, sourceNo={}", bizType, req.getSourceNo());
            throw ValidationException.of("积分发放处理中，请稍后重试");
        }

        // 4. 解析租户编码
        String tenantCode = resolveTenantCode(req.getTenantCode());

        // 5. 用户锁 + 事务
        try {
            PointsIssueResp resp = lockHelper.executeWithUserLock(req.getUserCode(), () -> {
                // 编程式事务：避免 @Transactional 同类自调用失效
                PointsIssueResp r = transactionTemplate.execute(status -> doIssue(req, tenantCode, sourceType));
                // 事务提交成功后缓存幂等结果，保证仅缓存成功结果
                idempotentHelper.cacheResult(bizType, req.getSourceNo(), JSON.toJSONString(r));
                return r;
            });
            log.info("积分发放成功, flowNo={}, userCode={}, points={}",
                    resp.getFlowNo(), req.getUserCode(), resp.getPoints());
            return resp;
        } catch (Exception e) {
            log.error("积分发放失败, userCode={}, sourceNo={}", req.getUserCode(), req.getSourceNo(), e);
            throw e;
        }
    }

    /**
     * 发放核心逻辑（事务内执行）。
     * <p>
     * 写 points_earn_record（available_points=points, used_points=0, is_used_up=0）+ 钱包累加。
     *
     * @param req        发放入参
     * @param tenantCode 租户编码
     * @param sourceType 来源类型
     * @return 发放结果
     */
    @Transactional(rollbackFor = Exception.class)
    public PointsIssueResp doIssue(PointsIssueReq req, String tenantCode, PointsSourceType sourceType) {
        // 获取或创建钱包
        PointsWallet wallet = walletService.getOrCreateWallet(tenantCode, req.getUserCode());

        // 生成流水号
        String flowNo = redisIdGenerator.generateIdWithPrefix(FLOW_NO_PREFIX);

        // 写获取流水
        PointsEarnRecord record = new PointsEarnRecord();
        record.setTenantCode(tenantCode);
        record.setUserCode(req.getUserCode());
        record.setFlowNo(flowNo);
        record.setEarnTime(LocalDateTime.now());
        record.setPoints(req.getPoints());
        record.setReason(req.getReason());
        // expire_time 为空时由 DB 默认值 2099-12-31 23:59:59 填充
        record.setExpireTime(req.getExpireTime());
        record.setUsedPoints(BigDecimal.ZERO);
        record.setAvailablePoints(req.getPoints());
        record.setIsUsedUp(0);
        record.setPointSourceType(sourceType.name());
        record.setSourceNo(req.getSourceNo());
        earnRecordMapper.insert(record);
        log.info("获取流水写入成功, flowNo={}, userCode={}, points={}", flowNo, req.getUserCode(), req.getPoints());

        // 钱包累加 available + total_earned
        walletService.addAvailable(tenantCode, req.getUserCode(), req.getPoints());

        // 构造响应（钱包新值 = 原值 + points）
        PointsIssueResp resp = new PointsIssueResp();
        resp.setFlowNo(flowNo);
        resp.setPoints(req.getPoints());
        resp.setAvailablePoints(wallet.getAvailablePoints().add(req.getPoints()));
        resp.setTotalEarnedPoints(wallet.getTotalEarnedPoints().add(req.getPoints()));
        return resp;
    }

    /**
     * 批量发放积分（同一用户多笔合并发放：获取流水一次批量插入 + 钱包一次累加各笔之和）。
     * <p>
     * 幂等与单笔 {@link #issuePoints} 口径一致：逐笔 sourceNo 幂等检测（命中笔目直接返回缓存结果）+
     * 逐笔处理中标记（冲突笔目跳过不发放，对应出参为 null）；用户锁内单事务完成全部明细批插与钱包一次累加，
     * 事务提交成功后逐笔缓存幂等结果。
     * <p>
     * 入参必须为同一 userCode，任一笔参数非法即整体失败；流水 expireTime 为空时显式取默认到期时间
     * （批量插入空值也写库，不经过 DB 默认值填充）。
     *
     * @param reqs 发放入参列表（同一 userCode）
     * @return 与入参顺序一致的发放结果；幂等命中笔目返回缓存结果，处理中冲突笔目为 null
     */
    public List<PointsIssueResp> issuePointsBatch(List<PointsIssueReq> reqs) {
        log.info("积分批量发放开始, size={}", reqs == null ? 0 : reqs.size());
        if (reqs == null || reqs.isEmpty()) {
            return new ArrayList<>();
        }

        // 1. 参数校验 + 精度归一（纯内存），批量发放限定同一用户
        String userCode = null;
        for (PointsIssueReq req : reqs) {
            validate(req);
            req.setPoints(req.getPoints().setScale(2, RoundingMode.HALF_UP));
            if (userCode == null) {
                userCode = req.getUserCode();
            } else if (!userCode.equals(req.getUserCode())) {
                throw ValidationException.of("批量发放仅支持同一用户");
            }
        }

        // 2. 解析来源类型与幂等业务类型
        PointsSourceType sourceType = parseSourceType(reqs.get(0).getPointSourceType());
        PointsIdempotentHelper.IdempotentBizType bizType =
                (sourceType == PointsSourceType.ADMIN_ISSUE)
                        ? PointsIdempotentHelper.IdempotentBizType.ADMIN_ISSUE
                        : PointsIdempotentHelper.IdempotentBizType.ISSUE;

        // 3. 逐笔幂等检测 + 处理中标记：命中笔目用缓存结果，冲突笔目跳过不发放
        PointsIssueResp[] results = new PointsIssueResp[reqs.size()];
        List<PointsIssueReq> pendingReqs = new ArrayList<>();
        List<Integer> pendingIndexes = new ArrayList<>();
        for (int i = 0; i < reqs.size(); i++) {
            PointsIssueReq req = reqs.get(i);
            PointsIdempotentHelper.IdempotentResult idem = idempotentHelper.tryIdempotent(bizType, req.getSourceNo());
            if (idem.isHit()) {
                log.info("积分发放幂等命中, bizType={}, sourceNo={}", bizType, req.getSourceNo());
                results[i] = JSON.parseObject(idem.getCachedResult(), PointsIssueResp.class);
                continue;
            }
            if (!idempotentHelper.markProcessing(bizType, req.getSourceNo())) {
                log.info("积分发放处理中, 跳过该笔发放, bizType={}, sourceNo={}", bizType, req.getSourceNo());
                continue;
            }
            pendingReqs.add(req);
            pendingIndexes.add(i);
        }
        if (pendingReqs.isEmpty()) {
            return Arrays.asList(results);
        }

        // 4. 解析租户编码
        String tenantCode = resolveTenantCode(reqs.get(0).getTenantCode());

        // 5. 用户锁 + 事务：明细批插 + 钱包一次累加
        try {
            List<PointsIssueResp> issued = lockHelper.executeWithUserLock(userCode, () -> {
                // 编程式事务：避免 @Transactional 同类自调用失效
                List<PointsIssueResp> r = transactionTemplate.execute(status -> doIssueBatch(tenantCode, sourceType, pendingReqs));
                // 事务提交成功后逐笔缓存幂等结果，保证仅缓存成功结果
                for (int i = 0; i < pendingReqs.size(); i++) {
                    idempotentHelper.cacheResult(bizType, pendingReqs.get(i).getSourceNo(), JSON.toJSONString(r.get(i)));
                }
                return r;
            });
            for (int i = 0; i < pendingIndexes.size(); i++) {
                results[pendingIndexes.get(i)] = issued.get(i);
            }
            log.info("积分批量发放成功, userCode={}, size={}", userCode, issued.size());
            return Arrays.asList(results);
        } catch (Exception e) {
            log.error("积分批量发放失败, userCode={}, size={}", userCode, pendingReqs.size(), e);
            throw e;
        }
    }

    /**
     * 批量发放核心逻辑（事务内执行）。
     * <p>
     * 写 points_earn_record（available_points=points, used_points=0, is_used_up=0）一次批量插入
     * + 钱包一次累加（available 与 total_earned 各加各笔之和）。
     *
     * @param tenantCode 租户编码
     * @param sourceType 来源类型
     * @param reqs       发放入参列表（同一 userCode，非空）
     * @return 各笔发放结果（按入参顺序）
     */
    private List<PointsIssueResp> doIssueBatch(String tenantCode, PointsSourceType sourceType, List<PointsIssueReq> reqs) {
        // 获取或创建钱包
        PointsWallet wallet = walletService.getOrCreateWallet(tenantCode, reqs.get(0).getUserCode());

        // 生成流水号并组装明细
        List<PointsEarnRecord> records = new ArrayList<>(reqs.size());
        for (PointsIssueReq req : reqs) {
            PointsEarnRecord record = new PointsEarnRecord();
            record.setTenantCode(tenantCode);
            record.setUserCode(req.getUserCode());
            record.setFlowNo(redisIdGenerator.generateIdWithPrefix(FLOW_NO_PREFIX));
            record.setEarnTime(LocalDateTime.now());
            record.setPoints(req.getPoints());
            record.setReason(req.getReason());
            // 批量插入空值也写库，expire_time 为空时显式取默认到期时间（与单条 DB 默认值口径一致）
            record.setExpireTime(req.getExpireTime() == null
                    ? LocalDateTime.parse(PointsConstants.DEFAULT_EXPIRE_TIME, DEFAULT_EXPIRE_TIME_FORMATTER)
                    : req.getExpireTime());
            record.setUsedPoints(BigDecimal.ZERO);
            record.setAvailablePoints(req.getPoints());
            record.setIsUsedUp(0);
            record.setPointSourceType(sourceType.name());
            record.setSourceNo(req.getSourceNo());
            records.add(record);
        }
        earnRecordMapper.insertBatch(records);
        log.info("获取流水批量写入成功, userCode={}, size={}", reqs.get(0).getUserCode(), records.size());

        // 钱包一次累加 available + total_earned（金额为各笔之和）
        BigDecimal totalPoints = BigDecimal.ZERO;
        for (PointsIssueReq req : reqs) {
            totalPoints = totalPoints.add(req.getPoints());
        }
        walletService.addAvailable(tenantCode, reqs.get(0).getUserCode(), totalPoints);

        // 构造响应（钱包新值 = 原值 + 各笔累计和）
        List<PointsIssueResp> resps = new ArrayList<>(reqs.size());
        BigDecimal accumulated = BigDecimal.ZERO;
        for (int i = 0; i < reqs.size(); i++) {
            accumulated = accumulated.add(reqs.get(i).getPoints());
            PointsIssueResp resp = new PointsIssueResp();
            resp.setFlowNo(records.get(i).getFlowNo());
            resp.setPoints(reqs.get(i).getPoints());
            resp.setAvailablePoints(wallet.getAvailablePoints().add(accumulated));
            resp.setTotalEarnedPoints(wallet.getTotalEarnedPoints().add(accumulated));
            resps.add(resp);
        }
        return resps;
    }

    /**
     * 参数校验
     */
    private void validate(PointsIssueReq req) {
        if (req.getUserCode() == null || req.getUserCode().isBlank()) {
            throw ValidationException.of("userCode 不能为空");
        }
        if (req.getPoints() == null || req.getPoints().signum() <= 0) {
            throw ValidationException.of("points 必须大于 0");
        }
        if (req.getSourceNo() == null || req.getSourceNo().isBlank()) {
            throw ValidationException.of("sourceNo 不能为空");
        }
    }

    /**
     * 解析积分来源类型
     */
    private PointsSourceType parseSourceType(String pointSourceType) {
        if (pointSourceType == null || pointSourceType.isBlank()) {
            return PointsSourceType.ISSUANCE;
        }
        try {
            return PointsSourceType.valueOf(pointSourceType);
        } catch (IllegalArgumentException e) {
            throw ValidationException.of("无效的积分来源类型: " + pointSourceType);
        }
    }

    /**
     * 解析租户编码：入参优先，为空时从登录态获取
     */
    private String resolveTenantCode(String tenantCode) {
        if (tenantCode != null && !tenantCode.isBlank()) {
            return tenantCode;
        }
        return IdentityContext.getTenantCode();
    }

}
