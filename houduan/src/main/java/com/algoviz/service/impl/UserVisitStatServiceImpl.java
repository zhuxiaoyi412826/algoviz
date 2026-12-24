package com.algoviz.service.impl;

import com.algoviz.entity.UserVisitStat;
import com.algoviz.mapper.StatAccumulatorMapper;
import com.algoviz.mapper.UserVisitStatMapper;
import com.algoviz.service.UserVisitStatService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Service
public class UserVisitStatServiceImpl implements UserVisitStatService {

    @Autowired
    private UserVisitStatMapper userVisitStatMapper;

    @Autowired
    private StatAccumulatorMapper statAccumulatorMapper;

    @Override
    @Transactional
    public boolean recordVisit(Long userId, String module) {
        if (module == null) {
            return false;
        }
        String m = module.toLowerCase();
        Date today = Date.valueOf(LocalDate.now());
        // 匿名访客（userId 为 null）只累计全局与当日访问量，不写个人统计行
        boolean hasUser = userId != null;
        switch (m) {
            case "ds":
                if (hasUser) userVisitStatMapper.recordDsVisit(userId);
                statAccumulatorMapper.incTotalDs();
                statAccumulatorMapper.incDailyDs(today);
                return true;
            case "algo":
                if (hasUser) userVisitStatMapper.recordAlgoVisit(userId);
                statAccumulatorMapper.incTotalAlgo();
                statAccumulatorMapper.incDailyAlgo(today);
                return true;
            case "oj":
                if (hasUser) userVisitStatMapper.recordOjVisit(userId);
                statAccumulatorMapper.incTotalOj();
                statAccumulatorMapper.incDailyOj(today);
                return true;
            case "ai":
                if (hasUser) userVisitStatMapper.recordAiVisit(userId);
                statAccumulatorMapper.incTotalAi();
                statAccumulatorMapper.incDailyAi(today);
                return true;
            default:
                return false;
        }
    }

    @Override
    public UserVisitStat getStats(Long userId) {
        UserVisitStat stat = userVisitStatMapper.findByUserId(userId);
        if (stat == null) {
            // 无行视为全 0，不落库（首次上报时 upsert 自动建行）
            stat = new UserVisitStat();
            stat.setUserId(userId);
            stat.setAiDialogues(0);
            stat.setDsVisits(0);
            stat.setAlgoVisits(0);
            stat.setOjVisits(0);
            stat.setUpdatedAt(LocalDateTime.now());
        }
        return stat;
    }

    @Override
    public void touchLogin(Long userId) {
        userVisitStatMapper.touchLogin(userId);
    }

    @Override
    public void initForUser(Long userId) {
        userVisitStatMapper.initForUser(userId);
    }
}
