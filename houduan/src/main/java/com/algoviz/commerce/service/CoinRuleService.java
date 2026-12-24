package com.algoviz.commerce.service;

import com.algoviz.entity.SystemConfig;
import com.algoviz.mapper.SystemConfigMapper;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * 金币奖励规则配置。
 * 规则统一存放在 system_config 表（config_group='coin'），后台可在线调整奖励额度；
 * 未配置或配置非法时一律回落到默认值，保证发放逻辑始终可用。
 */
@Service
public class CoinRuleService {
    /** 配置分组 */
    public static final String GROUP = "coin";

    public static final String FIRST_AC_EASY = "coin.first_ac.easy";
    public static final String FIRST_AC_MEDIUM = "coin.first_ac.medium";
    public static final String FIRST_AC_HARD = "coin.first_ac.hard";
    public static final String CHECKIN = "coin.checkin";
    public static final String MAKEUP_CHECKIN = "coin.makeup_checkin";
    public static final String SOLUTION = "coin.solution";
    public static final String FEATURED = "coin.featured";
    public static final String REGISTER = "coin.register";
    public static final String TIP_AMOUNTS = "coin.tip.amounts";

    /** 单个规则的默认值与展示文案 */
    private static final class Rule {
        final int defaultValue;
        final String label;
        final String description;
        Rule(int defaultValue, String label, String description) {
            this.defaultValue = defaultValue; this.label = label; this.description = description;
        }
    }

    /** 有序规则定义，顺序即后台页面展示顺序 */
    private static final LinkedHashMap<String, Rule> NUMERIC_RULES = new LinkedHashMap<>();
    static {
        NUMERIC_RULES.put(FIRST_AC_EASY, new Rule(5, "首次通过（简单）", "用户首次 AC 简单题发放的金币数"));
        NUMERIC_RULES.put(FIRST_AC_MEDIUM, new Rule(10, "首次通过（中等）", "用户首次 AC 中等题发放的金币数"));
        NUMERIC_RULES.put(FIRST_AC_HARD, new Rule(15, "首次通过（困难）", "用户首次 AC 困难题发放的金币数"));
        NUMERIC_RULES.put(CHECKIN, new Rule(10, "每日打卡", "完成当日一题打卡发放的金币数"));
        NUMERIC_RULES.put(MAKEUP_CHECKIN, new Rule(5, "补卡打卡", "补卡成功发放的金币数"));
        NUMERIC_RULES.put(SOLUTION, new Rule(20, "发布题解", "题解审核通过发放的金币数"));
        NUMERIC_RULES.put(FEATURED, new Rule(100, "题解首次精选", "题解首次被精选发放的金币数"));
        NUMERIC_RULES.put(REGISTER, new Rule(1000, "注册赠送", "新用户注册赠送的金币数"));
    }

    private static final List<Integer> DEFAULT_TIP_AMOUNTS = List.of(10, 20, 50);

    private final SystemConfigMapper systemConfigMapper;

    public CoinRuleService(SystemConfigMapper systemConfigMapper) {
        this.systemConfigMapper = systemConfigMapper;
    }

    /** 读取单个数值规则，缺失/非法时使用默认值 */
    private int value(String key) {
        Rule rule = NUMERIC_RULES.get(key);
        int fallback = rule == null ? 0 : rule.defaultValue;
        SystemConfig config = systemConfigMapper.findByKey(key);
        if (config == null || config.getValue() == null) return fallback;
        try {
            int parsed = Integer.parseInt(config.getValue().trim());
            return parsed >= 0 ? parsed : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /** 首次 AC 奖励（按题目难度） */
    public int firstAcAmount(String difficulty) {
        String level = difficulty == null ? "easy" : difficulty.toLowerCase(Locale.ROOT);
        if ("hard".equals(level)) return value(FIRST_AC_HARD);
        if ("medium".equals(level)) return value(FIRST_AC_MEDIUM);
        return value(FIRST_AC_EASY);
    }

    /** 打卡奖励（补卡与每日打卡不同） */
    public int checkinAmount(boolean makeup) {
        return value(makeup ? MAKEUP_CHECKIN : CHECKIN);
    }

    public int solutionAmount() { return value(SOLUTION); }

    public int featuredAmount() { return value(FEATURED); }

    public int registerAmount() { return value(REGISTER); }

    /** 允许的打赏金额列表（升序去重） */
    public List<Integer> tipAmounts() {
        SystemConfig config = systemConfigMapper.findByKey(TIP_AMOUNTS);
        if (config == null || config.getValue() == null || config.getValue().isBlank()) {
            return new ArrayList<>(DEFAULT_TIP_AMOUNTS);
        }
        TreeSet<Integer> amounts = new TreeSet<>();
        for (String part : config.getValue().split(",")) {
            try {
                int parsed = Integer.parseInt(part.trim());
                if (parsed > 0 && parsed <= 100000) amounts.add(parsed);
            } catch (NumberFormatException ignored) {
                // 跳过非法片段
            }
        }
        if (amounts.isEmpty()) return new ArrayList<>(DEFAULT_TIP_AMOUNTS);
        return new ArrayList<>(amounts);
    }

    /** 用户侧展示的规则文案（随配置实时变化） */
    public List<String> rulesText() {
        List<String> rules = new ArrayList<>();
        rules.add("首次AC：简单" + value(FIRST_AC_EASY) + "/中等" + value(FIRST_AC_MEDIUM)
                + "/困难" + value(FIRST_AC_HARD) + "金币");
        rules.add("每日打卡" + value(CHECKIN) + "金币，补卡" + value(MAKEUP_CHECKIN) + "金币");
        rules.add("发布题解" + value(SOLUTION) + "金币，首次精选" + value(FEATURED) + "金币");
        rules.add("打赏支持" + joinInts(tipAmounts(), "/") + "金币");
        return rules;
    }

    /** 后台读取：规则项 + 打赏金额 */
    public Map<String, Object> all() {
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map.Entry<String, Rule> entry : NUMERIC_RULES.entrySet()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("key", entry.getKey());
            item.put("label", entry.getValue().label);
            item.put("description", entry.getValue().description);
            item.put("value", value(entry.getKey()));
            item.put("defaultValue", entry.getValue().defaultValue);
            items.add(item);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("items", items);
        result.put("tipAmounts", tipAmounts());
        return result;
    }

    /** 后台保存：数值规则写入 system_config，键不存在时自动新增 */
    public Map<String, Object> save(Map<String, Object> values) {
        if (values == null) return all();
        for (Map.Entry<String, Rule> entry : NUMERIC_RULES.entrySet()) {
            Object raw = values.get(entry.getKey());
            if (raw == null || String.valueOf(raw).isBlank()) continue;
            int parsed = parseAmount(raw, entry.getValue().label);
            upsert(entry.getKey(), String.valueOf(parsed), entry.getValue().label, entry.getValue().description);
        }
        Object tipRaw = values.get(TIP_AMOUNTS);
        if (tipRaw != null && !String.valueOf(tipRaw).isBlank()) {
            List<Integer> amounts = normalizeTipAmounts(tipRaw);
            if (amounts.isEmpty()) throw new IllegalArgumentException("打赏金额必须为大于0的整数，最多5个");
            upsert(TIP_AMOUNTS, joinInts(amounts, ","), "打赏金额档位", "前台题解打赏可选金币档位，英文逗号分隔");
        }
        return all();
    }

    private List<Integer> normalizeTipAmounts(Object raw) {
        Collection<?> parts;
        if (raw instanceof Collection<?> collection) {
            parts = collection;
        } else {
            parts = Arrays.asList(String.valueOf(raw).split(","));
        }
        TreeSet<Integer> amounts = new TreeSet<>();
        for (Object part : parts) {
            if (part == null) continue;
            String text = String.valueOf(part).trim();
            if (text.isEmpty()) continue;
            int parsed;
            try {
                parsed = Integer.parseInt(text);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("打赏金额必须为整数：" + text);
            }
            if (parsed <= 0 || parsed > 100000) throw new IllegalArgumentException("打赏金额需在 1-100000 之间");
            amounts.add(parsed);
        }
        if (amounts.size() > 5) throw new IllegalArgumentException("打赏金额最多配置 5 个档位");
        return new ArrayList<>(amounts);
    }

    private int parseAmount(Object raw, String label) {
        int parsed;
        try {
            parsed = Integer.parseInt(String.valueOf(raw).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(label + "必须为整数");
        }
        if (parsed < 0 || parsed > 1000000) throw new IllegalArgumentException(label + "需在 0-1000000 之间");
        return parsed;
    }

    private void upsert(String key, String value, String label, String description) {
        SystemConfig config = new SystemConfig();
        config.setKey(key);
        config.setValue(value);
        config.setType("number");
        config.setLabel(label);
        config.setDescription(description);
        config.setConfigGroup(GROUP);
        systemConfigMapper.insertOrUpdate(config);
    }

    private static String joinInts(List<Integer> values, String separator) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) builder.append(separator);
            builder.append(values.get(i));
        }
        return builder.toString();
    }
}
