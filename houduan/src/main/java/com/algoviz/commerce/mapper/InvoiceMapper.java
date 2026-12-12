package com.algoviz.commerce.mapper;

import com.algoviz.commerce.entity.CommerceInvoice;
import org.apache.ibatis.annotations.*;
import java.util.List;

@Mapper
public interface InvoiceMapper {
    @Insert("INSERT INTO commerce_invoice(invoice_no,order_id,user_id,title,tax_no,invoice_type,amount,email,status) " +
            "VALUES(#{invoiceNo},#{orderId},#{userId},#{title},#{taxNo},#{invoiceType},#{amount},#{email},'APPLIED')")
    @Options(useGeneratedKeys=true,keyProperty="id")
    int insert(CommerceInvoice invoice);

    @Select("SELECT * FROM commerce_invoice WHERE order_id=#{orderId}")
    CommerceInvoice findByOrderId(@Param("orderId") String orderId);

    @Select("SELECT * FROM commerce_invoice WHERE id=#{id}")
    CommerceInvoice findById(@Param("id") Long id);

    @Select("SELECT * FROM commerce_invoice WHERE user_id=#{userId} ORDER BY applied_at DESC")
    List<CommerceInvoice> findByUser(@Param("userId") Long userId);

    @Select("SELECT * FROM commerce_invoice ORDER BY applied_at DESC")
    List<CommerceInvoice> findAll();

    @Update("UPDATE commerce_invoice SET status=#{status},file_url=#{fileUrl},reject_reason=#{rejectReason},handled_at=NOW() WHERE id=#{id} AND status='APPLIED'")
    int handle(@Param("id") Long id,@Param("status") String status,@Param("fileUrl") String fileUrl,@Param("rejectReason") String rejectReason);

    @Update("UPDATE commerce_invoice SET status='CANCELLED',handled_at=NOW(),reject_reason='订单已全额退款' WHERE order_id=#{orderId} AND status IN ('APPLIED','ISSUED')")
    int cancelByOrder(@Param("orderId") String orderId);
}
