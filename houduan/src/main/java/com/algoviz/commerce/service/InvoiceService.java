package com.algoviz.commerce.service;

import com.algoviz.commerce.entity.CommerceInvoice;
import com.algoviz.commerce.entity.CommerceOrder;
import com.algoviz.commerce.mapper.InvoiceMapper;
import com.algoviz.common.enums.ErrorCode;
import com.algoviz.common.exception.BusinessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class InvoiceService {
    private final InvoiceMapper invoiceMapper;
    private final CommerceOrderService orderService;
    public InvoiceService(InvoiceMapper invoiceMapper,CommerceOrderService orderService){this.invoiceMapper=invoiceMapper;this.orderService=orderService;}

    public CommerceInvoice apply(Long userId,String orderId,String title,String taxNo,String type,String email) {
        CommerceOrder order=orderService.ownedOrder(userId,orderId);
        if(!"FULFILLED".equals(order.getStatus()) || !"WECHAT".equals(order.getPaymentMethod()) || order.getPayAmount()<=0 || (order.getRefundAmount()!=null && order.getRefundAmount()>0)) {
            throw new IllegalStateException("仅已履约且未退款的人民币订单可申请发票");
        }
        if(invoiceMapper.findByOrderId(orderId)!=null) throw new BusinessException(ErrorCode.CONFLICT,"该订单已申请过发票");
        if(title==null || title.trim().length()<2 || title.trim().length()>200) throw new IllegalArgumentException("发票抬头长度应为2至200个字符");
        if(email==null || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) throw new IllegalArgumentException("接收邮箱格式不正确");
        String invoiceType=type==null?"PERSONAL":type.toUpperCase(Locale.ROOT);
        if(!"PERSONAL".equals(invoiceType) && !"ENTERPRISE".equals(invoiceType)) throw new IllegalArgumentException("发票类型不正确");
        if("ENTERPRISE".equals(invoiceType) && (taxNo==null || !taxNo.matches("[A-Z0-9]{15,20}"))) throw new IllegalArgumentException("企业发票需提供正确税号");
        CommerceInvoice invoice=new CommerceInvoice();
        invoice.setInvoiceNo("INV"+System.currentTimeMillis()+UUID.randomUUID().toString().replace("-","").substring(0,6).toUpperCase(Locale.ROOT));
        invoice.setOrderId(orderId); invoice.setUserId(userId); invoice.setTitle(title.trim()); invoice.setTaxNo(taxNo==null?null:taxNo.trim());
        invoice.setInvoiceType(invoiceType); invoice.setAmount(order.getPayAmount()); invoice.setEmail(email.trim());
        try{invoiceMapper.insert(invoice);}catch(DuplicateKeyException e){throw new BusinessException(ErrorCode.CONFLICT,"该订单已申请过发票");}
        return invoiceMapper.findByOrderId(orderId);
    }

    public List<CommerceInvoice> userInvoices(Long userId){return invoiceMapper.findByUser(userId);}
}
