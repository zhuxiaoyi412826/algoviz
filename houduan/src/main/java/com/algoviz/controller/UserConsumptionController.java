package com.algoviz.controller;

import com.algoviz.mapper.UserConsumptionMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户消费与金币统计（后台）
 * 消费口径：已支付订单的实付金额（扣除退款）
 */
@RestController
@RequestMapping("/api/user-consumption")
@Tag(name = "用户消费", description = "用户金币余额与消费统计接口")
public class UserConsumptionController {

    private static final Logger logger = LoggerFactory.getLogger(UserConsumptionController.class);

    @Autowired
    private UserConsumptionMapper userConsumptionMapper;

    @GetMapping
    @Operation(summary = "用户消费列表", description = "分页查询用户金币余额与累计消费，可按用户ID/用户名/昵称搜索")
    public Map<String, Object> list(@RequestParam(required = false) String keyword,
                                    @RequestParam(defaultValue = "1") int page,
                                    @RequestParam(defaultValue = "20") int pageSize) {
        if (pageSize > 100) pageSize = 100;
        if (page < 1) page = 1;
        int offset = (page - 1) * pageSize;

        Map<String, Object> result = new HashMap<>();
        boolean hasKeyword = keyword != null && !keyword.trim().isEmpty();
        List<Map<String, Object>> list;
        int total;
        if (hasKeyword) {
            String kw = keyword.trim();
            list = userConsumptionMapper.listConsumersByKeyword(kw, offset, pageSize);
            total = userConsumptionMapper.countConsumersByKeyword(kw);
        } else {
            list = userConsumptionMapper.listConsumers(offset, pageSize);
            total = userConsumptionMapper.countConsumers();
        }

        result.put("success", true);
        result.put("list", list);
        result.put("total", total);
        result.put("page", page);
        result.put("pageSize", pageSize);
        return result;
    }

    @GetMapping("/summary")
    @Operation(summary = "用户消费汇总", description = "有消费用户数、累计实付金额、已支付订单数、金币流水累计")
    public Map<String, Object> summary() {
        Map<String, Object> result = new HashMap<>();
        Map<String, Object> pay = userConsumptionMapper.selectPaySummary();
        Long coinFlow = userConsumptionMapper.selectCoinFlow();

        result.put("success", true);
        result.put("consumerCount", pay == null ? 0 : pay.get("consumerCount"));
        result.put("totalPaid", pay == null ? 0 : pay.get("totalPaid"));
        result.put("orderCount", pay == null ? 0 : pay.get("orderCount"));
        result.put("coinFlow", coinFlow == null ? 0 : coinFlow);
        return result;
    }

    @GetMapping("/{userId}/detail")
    @Operation(summary = "用户消费明细", description = "查询用户的金币余额、累计消费、订单明细与金币流水")
    public Map<String, Object> detail(@PathVariable long userId) {
        logger.info("查询用户消费明细：{}", userId);

        Map<String, Object> result = new HashMap<>();
        Map<String, Object> user = userConsumptionMapper.selectUserSummary(userId);
        if (user == null) {
            result.put("success", false);
            result.put("message", "用户不存在");
            return result;
        }
        result.put("success", true);
        result.put("user", user);
        result.put("orders", userConsumptionMapper.listOrders(userId));
        result.put("coinTransactions", userConsumptionMapper.listCoinTransactions(userId));
        return result;
    }
}
