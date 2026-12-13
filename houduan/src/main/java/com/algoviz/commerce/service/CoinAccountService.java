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

    public CoinAccountService(CoinAccountMapper coinMapper, UserMapper userMapper,
                              OJProblemMapper problemMapper, OJSolutionMapper solutionMapper) {
        this.coinMapper=coinMapper; this.userMapper=userMapper; this.problemMapper=problemMapper; this.solutionMapper=solutionMapper;
    }

    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public int grantFirstAc(Long userId,Long problemId) {
        OJProblem problem=problemMapper.getProblemById(problemId);
        if(problem==null) return 0;
        String difficulty=Objects.toString(problem.getDifficulty(),"easy").toLowerCase(Locale.ROOT);
        int amount="hard".equals(difficulty)?15:"medium".equals(difficulty)?10:5;
        return grant(userId,"FIRST_AC",String.valueOf(problemId),amount,"首次通过《"+problem.getTitle()+"》");
    }

    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public int grantCheckin(Long userId,LocalDate date,boolean makeup) {
        return grant(userId,makeup?"MAKEUP_CHECKIN":"DAILY_CHECKIN",date.toString(),makeup?5:10,(makeup?"补卡 ":"每日打卡 ")+date);
    }

    @Transactional
    public int grantSolution(Long userId,Long solutionId) {
        return grant(userId,"PUBLISH_SOLUTION",String.valueOf(solutionId),20,"发布题解");
    }

    @Transactional
    public int grantFeatured(Long userId,Long solutionId) {
        return grant(userId,"FEATURED_SOLUTION",String.valueOf(solutionId),100,"题解首次精选");
    }

    /** 注册金币已在注册逻辑中写入user表，这里只补记初始资金流水。 */
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void recordRegistrationReward(Long userId) {
        coinMapper.insertLedger(userId,"REGISTER","INITIAL",1000,"注册赠送金币");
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
        if(userMapper.deductCoins(userId.intValue(),amount)==0) throw new IllegalStateException("金币不足或账户状态异常");
    }

    @Transactional
    public Map<String,Object> tip(Long senderId,Long solutionId,int amount,String requestId) {
        if(amount!=10 && amount!=20 && amount!=50) throw new IllegalArgumentException("打赏金额仅支持10、20、50金币");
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
        result.put("rules",List.of("首次AC：简单5/中等10/困难15金币","每日打卡10金币，补卡5金币","发布题解20金币，首次精选100金币","打赏支持10/20/50金币"));
        return result;
    }
}
