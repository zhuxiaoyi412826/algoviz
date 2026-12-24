package com.algoviz.service.impl;

import com.algoviz.commerce.entity.CommerceOrder;
import com.algoviz.commerce.mapper.CommerceOrderMapper;
import com.algoviz.commerce.service.PaymentFulfillmentService;
import com.algoviz.common.enums.ErrorCode;
import com.algoviz.common.exception.BusinessException;
import com.algoviz.config.WechatPayConfig;
import com.algoviz.dto.CreateOrderResponse;
import com.algoviz.dto.QueryOrderResponse;
import com.algoviz.entity.Order;
import com.algoviz.entity.Product;
import com.algoviz.entity.User;
import com.algoviz.mapper.OrderMapper;
import com.algoviz.mapper.ProductMapper;
import com.algoviz.mapper.UserMapper;
import com.algoviz.service.EmailService;
import com.algoviz.service.PaymentService;
import com.algoviz.common.util.WechatPayUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.PrivateKey;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.security.PublicKey;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.io.InputStream;
import java.util.stream.Collectors;

@Service
public class PaymentServiceImpl implements PaymentService {

    private static final Logger logger = LoggerFactory.getLogger(PaymentServiceImpl.class);

    @Autowired
    private WechatPayConfig wechatPayConfig;

    @Autowired
    private ProductMapper productMapper;

    @Autowired
    private OrderMapper orderMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private EmailService emailService;

    /** 售后联系方式（application.yml: algoviz.shop.support-contact 配置，发给购买者的邮件尾部展示） */
    @Value("${algoviz.shop.support-contact:}")
    private String supportContact;

    @Value("${algoviz.commerce.mock-payment-enabled:false}")
    private boolean mockPaymentEnabled;

    @Value("${algoviz.commerce.coin-recharge-mock-enabled:false}")
    private boolean coinRechargeMockEnabled;

    @Autowired
    private CommerceOrderMapper commerceOrderMapper;

    @Autowired
    private PaymentFulfillmentService paymentFulfillmentService;

    private PrivateKey privateKey;
    private X509Certificate platformCertificate;

    /**
     * 初始化时加载私钥
     */
    private PrivateKey getPrivateKey() {
        if (privateKey == null) {
            try {
                String privateKeyPath = wechatPayConfig.getPrivateKeyPath();
                logger.info("尝试加载私钥，路径：{}", privateKeyPath);
                String privateKeyStr;

                // 从文件系统或类路径加载私钥
                if (privateKeyPath.startsWith("classpath:")) {
                    logger.info("使用类路径加载私钥");
                    Resource resource = new ClassPathResource(privateKeyPath.substring(10));
                    if (!resource.exists()) {
                        logger.error("私钥文件不存在于类路径: {}", privateKeyPath);
                        return null;
                    }
                    logger.info("私钥文件存在，开始读取");
                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                        privateKeyStr = reader.lines().collect(Collectors.joining("\n"));
                    }
                    logger.info("私钥文件读取完成，长度: {} 字符", privateKeyStr.length());
                } else {
                    logger.info("使用文件系统路径加载私钥");
                    java.nio.file.Path path = java.nio.file.Paths.get(privateKeyPath);
                    if (!java.nio.file.Files.exists(path)) {
                        logger.error("私钥文件不存在: {}", path.toAbsolutePath());
                        return null;
                    }
                    privateKeyStr = java.nio.file.Files.readString(path, StandardCharsets.UTF_8);
                }

                if (privateKeyStr == null || privateKeyStr.isEmpty()) {
                    logger.error("私钥内容为空");
                    return null;
                }

                // 检查私钥格式
                if (!privateKeyStr.contains("-----BEGIN PRIVATE KEY-----")) {
                    logger.warn("私钥格式可能不正确，缺少 BEGIN PRIVATE KEY 标记");
                }

                privateKey = WechatPayUtil.loadPrivateKey(privateKeyStr);
                logger.info("微信支付私钥加载成功");
            } catch (Exception e) {
                logger.error("加载微信支付私钥失败: {}", e.getMessage(), e);
                return null;
            }
        }
        return privateKey;
    }

    /**
     * 检查微信支付配置是否完整
     */
    private boolean isWechatPayConfigValid() {
        logger.info("========== 检查微信支付配置 ==========");
        
        boolean valid = true;
        
        // 检查商户号
        if (wechatPayConfig.getMchId() == null || wechatPayConfig.getMchId().isEmpty()) {
            logger.error("微信支付配置缺失：商户号(mch-id)为空");
            valid = false;
        } else {
            logger.info("商户号(mch-id): {}", wechatPayConfig.getMchId());
        }
        
        // 检查证书序列号
        if (wechatPayConfig.getCertSerialNo() == null || wechatPayConfig.getCertSerialNo().isEmpty()) {
            logger.error("微信支付配置缺失：证书序列号(cert-serial-no)为空");
            valid = false;
        } else {
            logger.info("证书序列号(cert-serial-no): {}", wechatPayConfig.getCertSerialNo());
        }
        
        // 检查API V3密钥
        if (wechatPayConfig.getApiV3Key() == null || wechatPayConfig.getApiV3Key().isEmpty()) {
            logger.error("微信支付配置缺失：API V3密钥(api-v3-key)为空");
            valid = false;
        } else {
            logger.info("API V3密钥(api-v3-key): {}", "******");
        }
        
        // 检查私钥路径
        if (wechatPayConfig.getPrivateKeyPath() == null || wechatPayConfig.getPrivateKeyPath().isEmpty()) {
            logger.error("微信支付配置缺失：私钥路径(private-key-path)为空");
            valid = false;
        } else {
            logger.info("私钥路径(private-key-path): {}", wechatPayConfig.getPrivateKeyPath());
        }
        
        // 检查私钥是否能正常加载
        PrivateKey key = getPrivateKey();
        if (key == null) {
            logger.error("微信支付配置无效：私钥加载失败");
            valid = false;
        } else {
            logger.info("私钥加载状态: 成功");
        }
        
        // 检查证书路径
        if (wechatPayConfig.getCertPath() == null || wechatPayConfig.getCertPath().isEmpty()) {
            logger.warn("微信支付配置警告：证书路径(cert-path)为空（Native支付不需要证书文件）");
        } else {
            logger.info("证书路径(cert-path): {}", wechatPayConfig.getCertPath());
        }
        
        // 检查回调地址
        if (wechatPayConfig.getNotifyUrl() == null || wechatPayConfig.getNotifyUrl().isEmpty()) {
            logger.error("微信支付配置缺失：回调地址(notify-url)为空");
            valid = false;
        } else {
            logger.info("回调地址(notify-url): {}", wechatPayConfig.getNotifyUrl());
        }
        
        logger.info("微信支付配置校验结果: {}", valid ? "有效" : "无效");
        logger.info("======================================");
        
        return valid;
    }

    @Override
    public List<Product> getProductList() {
        logger.info("获取商品列表");
        List<Product> products = productMapper.getAllProducts();
        // 资料下载链接仅随订单邮件发放，公开接口不下发
        products.forEach(p -> p.setMaterialUrl(null));
        return products;
    }

    @Override
    public Product getProduct(String productId) {
        logger.info("获取商品详情：{}", productId);
        Product product = productMapper.getProductById(productId);
        if (product != null) {
            product.setMaterialUrl(null);
        }
        return product;
    }

    @Override
    public boolean isMockPaymentEnabled() {
        return mockPaymentEnabled;
    }

    @Override
    public boolean isCoinRechargeMockEnabled() {
        return coinRechargeMockEnabled;
    }

    private boolean isMockCoinRecharge(String orderId) {
        if (!coinRechargeMockEnabled) return false;
        CommerceOrder order = commerceOrderMapper.findByOrderId(orderId);
        return order != null && "COIN_RECHARGE".equals(order.getItemType());
    }

    @Override
    public String createPaymentCode(String orderId, String description, int amount) {
        if (mockPaymentEnabled || isMockCoinRecharge(orderId)) {
            logger.warn("开发模拟支付已开启，订单 {} 使用模拟二维码", orderId);
            return WechatPayUtil.generateQRCodeText(orderId, description, amount);
        }
        if (!isWechatPayConfigValid()) {
            throw new BusinessException(ErrorCode.WECHAT_PAY_ERROR, "微信支付配置不完整，请联系管理员");
        }
        try {
            return WechatPayUtil.createNativeOrder(wechatPayConfig.getAppid(), wechatPayConfig.getMchId(),
                    wechatPayConfig.getCertSerialNo(), getPrivateKey(), wechatPayConfig.getNotifyUrl(),
                    orderId, description, amount);
        } catch (Exception e) {
            logger.error("创建微信支付订单失败: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.WECHAT_PAY_ERROR, "微信支付下单失败，请稍后重试");
        }
    }

    @Override
    public CreateOrderResponse createOrder(String productId, Long userId) {
        logger.info("========== 创建订单开始 ==========");
        logger.info("商品ID：{}，用户ID：{}", productId, userId);

        Product product = productMapper.getProductById(productId);
        if (product == null) {
            logger.error("商品不存在：{}", productId);
            logger.info("========== 创建订单结束(失败) ==========");
            return CreateOrderResponse.fail("商品不存在");
        }
        
        logger.info("商品信息：ID={}, 名称={}, 价格={}分", 
                product.getProductId(), product.getProductName(), product.getPrice());

        // 生成订单号
        String orderId = WechatPayUtil.generateOutTradeNo();
        logger.info("生成订单号：{}", orderId);

        // 创建订单
        Order order = new Order();
        order.setOrderId(orderId);
        order.setProductId(productId);
        order.setProductName(product.getProductName());
        order.setAmount(product.getPrice());
        order.setUserId(userId);
        order.setStatus("PENDING");
        order.setCreateTime(LocalDateTime.now());
        order.setUpdateTime(LocalDateTime.now());

        // 插入数据库
        orderMapper.insertOrder(order);
        logger.info("订单已保存到数据库");

        String qrCodeText = createPaymentCode(orderId, product.getProductName(), product.getPrice());

        CreateOrderResponse response = CreateOrderResponse.success(orderId, qrCodeText,
                product.getProductName(), product.getPrice());
        response.setMockPaymentEnabled(mockPaymentEnabled);
        return response;
    }

    @Override
    public QueryOrderResponse queryOrder(String orderId) {
        logger.info("查询订单状态：{}", orderId);

        Order order = orderMapper.getOrderById(orderId);
        if (order == null) {
            logger.error("订单不存在：{}", orderId);
            return QueryOrderResponse.fail("订单不存在");
        }

        return QueryOrderResponse.success(order.getStatus(), orderId,
                order.getProductName(), order.getAmount());
    }

    @Override
    @Transactional
    public void handlePaymentCallback(String jsonData, Map<String, String> headers) {
        verifyCallbackSignature(jsonData, headers);
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            com.fasterxml.jackson.databind.JsonNode root = mapper.readTree(jsonData);
            com.fasterxml.jackson.databind.JsonNode resource = root.path("resource");
            if (resource.isMissingNode()) throw new IllegalArgumentException("回调缺少resource");
            String decryptedData = WechatPayUtil.decryptNotifyData(resource.path("ciphertext").asText(),
                    resource.path("nonce").asText(), resource.path("associated_data").asText(""),
                    wechatPayConfig.getApiV3Key());
            com.fasterxml.jackson.databind.JsonNode notifyData = mapper.readTree(decryptedData);
            if (!"SUCCESS".equals(notifyData.path("trade_state").asText())) return;
            String outTradeNo = notifyData.path("out_trade_no").asText();
            String transactionId = notifyData.path("transaction_id").asText();
            Order order = orderMapper.getOrderById(outTradeNo);
            if (order == null) throw new IllegalArgumentException("回调订单不存在");
            int paidAmount = notifyData.path("amount").path("total").asInt(-1);
            if (paidAmount != order.getAmount()) throw new IllegalArgumentException("回调金额与订单不一致");
            if (!wechatPayConfig.getMchId().equals(notifyData.path("mchid").asText())
                    || !wechatPayConfig.getAppid().equals(notifyData.path("appid").asText())) {
                throw new IllegalArgumentException("回调商户或应用信息不一致");
            }
            int updated = orderMapper.updateOrderPaymentInfo(outTradeNo, transactionId, transactionId);
            if (updated > 0) {
                if (commerceOrderMapper.findByOrderId(outTradeNo) != null) {
                    paymentFulfillmentService.fulfill(outTradeNo);
                } else {
                    notifyPaidUser(outTradeNo);
                }
            }
            logger.info("订单支付回调处理完成：{}", outTradeNo);
        } catch (Exception e) {
            throw new IllegalStateException("支付回调处理失败：" + e.getMessage(), e);
        }
    }

    private void verifyCallbackSignature(String body, Map<String, String> headers) {
        try {
            String timestamp = header(headers, "Wechatpay-Timestamp");
            String nonce = header(headers, "Wechatpay-Nonce");
            String signature = header(headers, "Wechatpay-Signature");
            String serial = header(headers, "Wechatpay-Serial");
            long callbackTime = Long.parseLong(timestamp);
            if (Math.abs(System.currentTimeMillis() / 1000 - callbackTime) > 300) {
                throw new IllegalArgumentException("回调时间戳已过期");
            }
            X509Certificate certificate = getPlatformCertificate();
            if (!certificate.getSerialNumber().toString(16).equalsIgnoreCase(serial)) {
                throw new IllegalArgumentException("回调平台证书序列号不匹配");
            }
            if (!WechatPayUtil.verifyNotification(timestamp, nonce, body, signature, certificate.getPublicKey())) {
                throw new IllegalArgumentException("回调验签失败");
            }
        } catch (Exception e) {
            throw new IllegalStateException("微信支付回调验签失败：" + e.getMessage(), e);
        }
    }

    private String header(Map<String, String> headers, String name) {
        String value = headers.entrySet().stream().filter(e -> name.equalsIgnoreCase(e.getKey()))
                .map(Map.Entry::getValue).findFirst().orElse(null);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("缺少回调请求头 " + name);
        return value;
    }

    private X509Certificate getPlatformCertificate() throws Exception {
        if (platformCertificate == null) {
            String path = wechatPayConfig.getPlatformCertPath();
            if (path == null || path.isBlank()) throw new IllegalStateException("未配置微信支付平台证书");
            InputStream input;
            if (path.startsWith("classpath:")) {
                Resource resource = new ClassPathResource(path.substring(10));
                input = resource.getInputStream();
            } else {
                input = java.nio.file.Files.newInputStream(java.nio.file.Paths.get(path));
            }
            try (InputStream in = input) {
                platformCertificate = (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(in);
            }
        }
        return platformCertificate;
    }

    @Override
    public String decryptCallback(String jsonData, Map<String, String> headers) {
        verifyCallbackSignature(jsonData, headers);
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            com.fasterxml.jackson.databind.JsonNode resource = mapper.readTree(jsonData).path("resource");
            if (resource.isMissingNode()) throw new IllegalArgumentException("回调缺少resource");
            return WechatPayUtil.decryptNotifyData(resource.path("ciphertext").asText(), resource.path("nonce").asText(),
                    resource.path("associated_data").asText(""), wechatPayConfig.getApiV3Key());
        } catch (Exception e) {
            throw new IllegalStateException("回调解密失败：" + e.getMessage(), e);
        }
    }

    @Override
    public String refundOrder(String orderId, String refundNo, int refundAmount, int totalAmount, String reason) {
        if (mockPaymentEnabled) return "MOCK-REFUND-" + refundNo;
        if (!isWechatPayConfigValid()) throw new IllegalStateException("微信支付配置不完整，无法退款");
        try {
            return WechatPayUtil.createRefund(wechatPayConfig.getMchId(), wechatPayConfig.getCertSerialNo(),
                    getPrivateKey(), orderId, refundNo, refundAmount, totalAmount, reason);
        } catch (Exception e) {
            throw new IllegalStateException("微信退款失败：" + e.getMessage(), e);
        }
    }

    @Override
    @Transactional
    public void mockPayment(String orderId) {
        if (!mockPaymentEnabled && !isMockCoinRecharge(orderId)) throw new BusinessException(ErrorCode.BAD_REQUEST,"模拟支付未开启");
        Order order = orderMapper.getOrderById(orderId);
        if (order == null) throw new IllegalArgumentException("订单不存在");
        if ("SUCCESS".equals(order.getStatus())) return;
        String transactionId = "MOCK-" + System.currentTimeMillis();
        int updated = orderMapper.updateOrderPaymentInfo(orderId, transactionId, transactionId);
        if (updated == 0) return;
        if (commerceOrderMapper.findByOrderId(orderId) != null) paymentFulfillmentService.fulfill(orderId);
        else notifyPaidUser(orderId);
    }

    /**
     * 钱商品（非金币商品）支付成功后：向购买用户邮箱发送资料发放邮件。
     * 内容 = 商品介绍 + 资料下载链接（product.material_url，后台商品管理配置）+ 售后联系方式。
     */
    private void notifyPaidUser(String orderId) {
        try {
            Order order = orderMapper.getOrderById(orderId);
            if (order == null) {
                logger.warn("发送资料邮件失败：订单不存在 {}", orderId);
                return;
            }
            if (!"SUCCESS".equals(order.getStatus())) {
                logger.warn("订单未支付成功，不发送资料邮件：{}", orderId);
                return;
            }
            if (order.getUserId() == null) {
                logger.warn("订单无用户信息，跳过资料邮件：{}", orderId);
                return;
            }
            User user = userMapper.findById(order.getUserId().intValue());
            if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
                logger.warn("购买用户无邮箱，跳过资料邮件：订单={}, userId={}", orderId, order.getUserId());
                return;
            }
            Product product = productMapper.getProductById(order.getProductId());
            if (product == null) {
                logger.warn("商品已不存在，跳过资料邮件：订单={}", orderId);
                return;
            }

            StringBuilder sb = new StringBuilder();
            sb.append("您好！\n\n");
            sb.append("您在 AlgoViz 已成功购买《").append(product.getProductName()).append("》，感谢支持！\n\n");
            sb.append("【商品说明】\n")
              .append(product.getDescription() == null || product.getDescription().isBlank()
                      ? "（无附加说明）" : product.getDescription())
              .append("\n\n");
            sb.append("【资料下载】\n");
            if (product.getMaterialUrl() != null && !product.getMaterialUrl().isBlank()) {
                sb.append("点击以下链接即可下载相关资料：\n");
                sb.append(product.getMaterialUrl());
            } else {
                sb.append("本商品的资料下载链接正在准备中，请联系售后获取资料。");
            }
            sb.append("\n\n");
            sb.append("【售后支持】\n");
            sb.append(supportContact == null || supportContact.isBlank()
                    ? "如有任何问题，请直接回复本邮件，我们会尽快为您处理。" : supportContact);
            sb.append("\n\n—— AlgoViz 团队");

            boolean ok = emailService.sendNotificationEmail(user.getEmail(),
                    "购买成功 ·《" + product.getProductName() + "》资料发放", sb.toString());
            logger.info("购买资料邮件发送{}：order={}, to={}",
                    ok ? "成功" : "失败(请检查邮件配置)", orderId, user.getEmail());
        } catch (Exception e) {
            logger.error("发送购买资料邮件异常，orderId={}", orderId, e);
        }
    }
}
