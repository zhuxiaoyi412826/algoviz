package com.algoviz.commerce.service;

import com.algoviz.commerce.mapper.CoinAccountMapper;
import com.algoviz.common.enums.ErrorCode;
import com.algoviz.common.exception.BusinessException;
import com.algoviz.entity.OJProblem;
import com.algoviz.entity.OJSolution;
import com.algoviz.entity.User;
import com.algoviz.mapper.OJProblemMapper;
import com.algoviz.mapper.OJSolutionMapper;
import com.algoviz.mapper.UserMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.*;

@Service
public class CoinAccountService {
    private final CoinAccountMapper coinMapper;
    private final UserMapper userMapper;
    private final OJProblemMapper problemMapper;
    private final OJSolutionMapper solutionMapper;
    private final CoinRuleService ruleService;

    public CoinAccountService(CoinAccountMapper coinMapper, UserMapper userMapper,
                              OJProblemMapper problemMapper, OJSolutionMapper solutionMapper,
                              CoinRuleService ruleService) {
        this.coinMapper=coinMapper; this.userMapper=userMapper; this.problemMapper=problemMapper;
        this.solutionMapper=solutionMapper; this.ruleService=ruleService;
    }

    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public int grantFirstAc(Long userId,Long problemId) {
        OJProblem problem=problemMapper.getProblemById(problemId);
        if(problem==null) return 0;
        String difficulty=Objects.toString(problem.getDifficulty(),"easy").toLowerCase(Locale.ROOT);
        int amount=ruleService.firstAcAmount(difficulty);
        return grant(userId,"FIRST_AC",String.valueOf(problemId),amount,"首次通过《"+problem.getTitle()+"》");
    }

    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public int grantCheckin(Long userId,LocalDate date,boolean makeup) {
        int amount=ruleService.checkinAmount(makeup);
        return grant(userId,makeup?"MAKEUP_CHECKIN":"DAILY_CHECKIN",date.toString(),amount,(makeup?"补卡 ":"每日打卡 ")+date);
    }

    @Transactional
    public int grantSolution(Long userId,Long solutionId) {
        return grant(userId,"PUBLISH_SOLUTION",String.valueOf(solutionId),ruleService.solutionAmount(),"发布题解");
    }

    @Transactional
    public int grantFeatured(Long userId,Long solutionId) {
        return grant(userId,"FEATURED_SOLUTION",String.valueOf(solutionId),ruleService.featuredAmount(),"题解首次精选");
    }

    /** 注册金币已在注册逻辑中写入user表，这里只补记初始资金流水。 */
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void recordRegistrationReward(Long userId) {
        coinMapper.insertLedger(userId,"REGISTER","INITIAL",ruleService.registerAmount(),"注册赠送金币");
    }

    @Transactional
    public int grant(Long userId,String bizType,String sourceId,int amount,String remark) {
        if(amount<=0) return 0;
        if(coinMapper.insertLedger(userId,bizType,sourceId,amount,remark)==0) return 0;
        if(userMapper.updateCoins(userId.intValue(),amount)==0) throw new IllegalStateException("用户不存在，金币发放已回滚");
        return amount;
    }

    @Transactional
    public void deduct(Long userId,String bizType,String sourceId,int amount,String remark) {
        if(amount<=0) throw new IllegalArgumentException("扣减金币必须大于0");
        if(coinMapper.insertLedger(userId,bizType,sourceId,-amount,remark)==0) return;
        if(userMapper.deductCoins(userId.intValue(),amount)==0) throw new BusinessException(ErrorCode.INSUFFICIENT_COINS);
    }

    @Transactional
    public Map<String,Object> tip(Long senderId,Long solutionId,int amount,String requestId) {
        if(!ruleService.tipAmounts().contains(amount)) throw new IllegalArgumentException("打赏金额仅支持"+String.join("、",ruleService.tipAmounts().stream().map(String::valueOf).toList())+"金币");
        if(requestId==null || !requestId.matches("[A-Za-z0-9_-]{8,100}")) throw new IllegalArgumentException("请求ID格式不正确");
        Map<String,Object> existing=coinMapper.findTransferForUpdate(requestId);
        if(existing!=null) return idempotentTransfer(existing,senderId,solutionId,amount);
        OJSolution solution=solutionMapper.selectById(solutionId);
        if(solution==null || !"PUBLISHED".equals(solution.getStatus())) throw new IllegalArgumentException("题解不存在或不可打赏");
        Long receiverId=solution.getUserId();
        if(Objects.equals(senderId,receiverId)) throw new BusinessException(ErrorCode.BAD_REQUEST,"不能打赏自己的题解");
        try {
            coinMapper.insertTransfer(requestId,senderId,receiverId,"SOLUTION",solutionId,amount);
        } catch(DuplicateKeyException e) {
            return idempotentTransfer(coinMapper.findTransferForUpdate(requestId),senderId,solutionId,amount);
        }
        deduct(senderId,"TIP_OUT",requestId,amount,"打赏题解#"+solutionId);
        grant(receiverId,"TIP_IN",requestId,amount,"收到题解打赏#"+solutionId);
        Map<String,Object> result=new LinkedHashMap<>(coinMapper.findTransfer(requestId));
        result.put("idempotent",false); return result;
    }

    private Map<String,Object> idempotentTransfer(Map<String,Object> transfer,Long senderId,Long solutionId,int amount) {
        if(transfer==null) throw new IllegalStateException("打赏请求处理中，请稍后查询结果");
        boolean same=Objects.equals(((Number)transfer.get("sender_id")).longValue(),senderId)
                && Objects.equals(((Number)transfer.get("target_id")).longValue(),solutionId)
                && ((Number)transfer.get("amount")).intValue()==amount
                && "SOLUTION".equals(transfer.get("target_type"));
        if(!same) throw new IllegalStateException("请求ID已被其他打赏使用");
        Map<String,Object> result=new LinkedHashMap<>(transfer);
        result.put("idempotent",true);
        return result;
    }

    public Map<String,Object> account(Long userId,int page,int size) {
        User user=userMapper.findById(userId.intValue());
        int safePage=Math.max(1,page),safeSize=Math.max(1,Math.min(size,100));
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("coins",user==null||user.getCoins()==null?0:user.getCoins());
        result.put("summary",coinMapper.summarize(userId));
        result.put("transactions",coinMapper.findLedger(userId,(safePage-1)*safeSize,safeSize));
        result.put("rules",ruleService.rulesText());
        result.put("tipAmounts",ruleService.tipAmounts());
        return result;
    }

    /**
     * 后台人工调整金币：正数发放、负数扣减，均写入 coin_transaction 流水。
     * 操作人信息由 OperationLogAspect 统一记录到 operation_log。
     */
    @Transactional
    public Map<String,Object> adjust(Long userId,int amount,String remark) {
        if(amount==0) throw new BusinessException(ErrorCode.BAD_REQUEST,"调整数量不能为0");
        User user=userMapper.findById(userId.intValue());
        if(user==null) throw new BusinessException(ErrorCode.USER_NOT_FOUND,"用户不存在");
        int before=user.getCoins()==null?0:user.getCoins();
        if(amount<0 && before < -amount) throw new BusinessException(ErrorCode.BAD_REQUEST,"用户当前金币不足，无法扣减");
        String sourceId="ADMIN-"+UUID.randomUUID();
        String detail=remark==null||remark.isBlank()?"管理员人工调整":"管理员人工调整："+remark.trim();
        if(amount>0) grant(userId,"ADMIN_ADJUST",sourceId,amount,detail);
        else deduct(userId,"ADMIN_ADJUST",sourceId,-amount,detail);
        User after=userMapper.findById(userId.intValue());
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("userId",userId);
        result.put("username",user.getUsername());
        result.put("delta",amount);
        result.put("coinBefore",before);
        result.put("coinAfter",after==null?before:after.getCoins());
        return result;
    }
}
