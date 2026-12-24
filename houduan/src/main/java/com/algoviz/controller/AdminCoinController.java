package com.algoviz.controller;

import com.algoviz.aspect.LogOperation;
import com.algoviz.commerce.mapper.CoinAccountMapper;
import com.algoviz.commerce.service.CoinAccountService;
import com.algoviz.commerce.service.CoinRuleService;
import com.algoviz.entity.CoinProduct;
import com.algoviz.entity.CoinPurchase;
import com.algoviz.entity.User;
import com.algoviz.mapper.UserMapper;
import com.algoviz.service.CoinService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/coin/admin")
@Tag(name = "金币系统(后台)", description = "金币商品管理、流水审计、打赏记录、人工调整与奖励规则配置")
public class AdminCoinController {

    @Autowired
    private CoinService coinService;

    @Autowired
    private CoinAccountService coinAccountService;

    @Autowired
    private CoinRuleService coinRuleService;

    @Autowired
    private CoinAccountMapper coinAccountMapper;

    @Autowired
    private UserMapper userMapper;

    // ===== 商品管理 =====

    @GetMapping("/products")
    @Operation(summary = "获取所有金币商品", description = "管理端获取全部商品（含下架）")
    public Map<String, Object> getAllProducts() {
        Map<String, Object> result = new HashMap<>();
        List<CoinProduct> products = coinService.getAllProducts();
        result.put("success", true);
        result.put("products", products);
        result.put("count", products.size());
        return result;
    }

    @PostMapping("/products")
    @Operation(summary = "新增金币商品")
    public Map<String, Object> createProduct(@RequestBody CoinProduct product) {
        Map<String, Object> result = new HashMap<>();
        CoinProduct created = coinService.createProduct(product);
        result.put("success", true);
        result.put("product", created);
        return result;
    }

    @PutMapping("/products/{productId}")
    @Operation(summary = "编辑金币商品")
    public Map<String, Object> updateProduct(@PathVariable String productId, @RequestBody CoinProduct product) {
        product.setProductId(productId);
        Map<String, Object> result = new HashMap<>();
        CoinProduct updated = coinService.updateProduct(product);
        result.put("success", true);
        result.put("product", updated);
        return result;
    }

    @DeleteMapping("/products/{productId}")
    @Operation(summary = "删除金币商品")
    public Map<String, Object> deleteProduct(@PathVariable String productId) {
        Map<String, Object> result = new HashMap<>();
        boolean ok = coinService.deleteProduct(productId);
        result.put("success", ok);
        result.put("message", ok ? "删除成功" : "删除失败");
        return result;
    }

    // ===== 购买记录查询 =====

    @GetMapping("/purchases")
    @Operation(summary = "分页查询购买记录", description = "分页查询所有用户的金币购买记录，支持关键词搜索，默认每页100条")
    public Map<String, Object> getAllPurchases(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "100") int pageSize) {
        Map<String, Object> result = new HashMap<>();
        List<CoinPurchase> purchases = coinService.getPurchasesByPage(keyword, page, pageSize);
        int total = coinService.countPurchasesForPage(keyword);
        result.put("success", true);
        result.put("purchases", purchases);
        result.put("total", total);
        result.put("page", page);
        result.put("pageSize", pageSize);
        return result;
    }

    @GetMapping("/stats")
    @Operation(summary = "金币系统统计", description = "总消耗/购买次数/商品数")
    public Map<String, Object> getStats() {
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.putAll(coinService.getStats());
        return result;
    }

    // ===== 金币流水审计 =====

    @GetMapping("/transactions")
    @Operation(summary = "分页查询金币流水", description = "支持按用户ID、业务类型、关键字（用户名/备注/来源ID）、时间范围筛选")
    public Map<String, Object> getTransactions(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String bizType,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(pageSize, 200));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("transactions", coinAccountMapper.findAdminLedger(userId, bizType, keyword, startDate, endDate,
                (safePage - 1) * safeSize, safeSize));
        result.put("total", coinAccountMapper.countAdminLedger(userId, bizType, keyword, startDate, endDate));
        result.put("summary", coinAccountMapper.summarizeAdminLedger(userId, bizType, keyword, startDate, endDate));
        result.put("page", safePage);
        result.put("pageSize", safeSize);
        return result;
    }

    @GetMapping("/transactions/biz-types")
    @Operation(summary = "金币流水业务类型列表", description = "用于流水审计页面的业务类型筛选下拉")
    public Map<String, Object> getBizTypes() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("bizTypes", coinAccountMapper.distinctBizTypes());
        return result;
    }

    // ===== 打赏记录 =====

    @GetMapping("/transfers")
    @Operation(summary = "分页查询打赏记录", description = "支持按打赏人/收赏人用户名、请求ID搜索")
    public Map<String, Object> getTransfers(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(pageSize, 200));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("transfers", coinAccountMapper.findAdminTransfers(keyword,
                (safePage - 1) * safeSize, safeSize));
        result.put("total", coinAccountMapper.countAdminTransfers(keyword));
        result.put("summary", coinAccountMapper.summarizeAdminTransfers());
        result.put("page", safePage);
        result.put("pageSize", safeSize);
        return result;
    }

    // ===== 人工发放 / 扣减 =====

    @PostMapping("/adjust")
    @LogOperation(module = "金币管理", action = "人工调整")
    @Operation(summary = "人工发放或扣减金币", description = "amount 为正数发放、负数扣减，全部写入金币流水并记录操作日志")
    public Map<String, Object> adjust(@RequestBody Map<String, Object> body) {
        Object userIdRaw = body.get("userId");
        Object amountRaw = body.get("amount");
        if (userIdRaw == null || amountRaw == null) {
            throw new IllegalArgumentException("用户ID与调整数量不能为空");
        }
        Long userId;
        int amount;
        try {
            userId = Long.parseLong(String.valueOf(userIdRaw).trim());
            amount = Integer.parseInt(String.valueOf(amountRaw).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("用户ID与调整数量必须为整数");
        }
        String remark = body.get("remark") == null ? null : String.valueOf(body.get("remark"));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", coinAccountService.adjust(userId, amount, remark));
        return result;
    }

    @GetMapping("/users")
    @Operation(summary = "搜索用户", description = "人工调整金币时按用户名/邮箱模糊搜索用户")
    public Map<String, Object> searchUsers(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(pageSize, 50));
        List<User> users = userMapper.searchUsersByPage(keyword, (safePage - 1) * safeSize, safeSize);
        List<Map<String, Object>> list = new ArrayList<>();
        for (User user : users) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", user.getId());
            item.put("username", user.getUsername());
            item.put("email", user.getEmail());
            item.put("coins", user.getCoins());
            list.add(item);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("users", list);
        return result;
    }

    // ===== 奖励规则配置 =====

    @GetMapping("/rules")
    @Operation(summary = "查询金币奖励规则", description = "返回各奖励项的当前额度与默认值，以及打赏档位")
    public Map<String, Object> getRules() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.putAll(coinRuleService.all());
        return result;
    }

    @PutMapping("/rules")
    @LogOperation(module = "金币管理", action = "规则配置")
    @Operation(summary = "保存金币奖励规则", description = "修改后立即生效，下一次奖励发放使用新额度")
    public Map<String, Object> updateRules(@RequestBody Map<String, Object> body) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.putAll(coinRuleService.save(body));
        return result;
    }
}
