package com.algoviz.commerce.service;

import com.algoviz.commerce.entity.CommerceOrder;
import com.algoviz.commerce.mapper.CommerceOrderMapper;
import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CommerceReconcileService {
    private final CommerceOrderMapper orderMapper;
    public CommerceReconcileService(CommerceOrderMapper orderMapper){this.orderMapper=orderMapper;}

    public Map<String,Object> report(LocalDate start,LocalDate end) {
        LocalDateTime from=start.atStartOfDay(),to=end.plusDays(1).atStartOfDay();
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("start",start); result.put("end",end); result.put("summary",orderMapper.summarize(from,to));
        result.put("differences",orderMapper.findDifferences(from,to)); result.put("orders",orderMapper.findPaidBetween(from,to));
        return result;
    }

    public byte[] csv(LocalDate start,LocalDate end) {
        LocalDateTime from=start.atStartOfDay(),to=end.plusDays(1).atStartOfDay();
        StringBuilder text=new StringBuilder("订单号,用户ID,内容类型,内容名称,实收(gross分),退款(refund分),净额(net分),状态,支付时间\r\n");
        for(CommerceOrder o:orderMapper.findPaidBetween(from,to)) {
            int refund=o.getRefundAmount()==null?0:o.getRefundAmount();
            row(text,o.getOrderId(),String.valueOf(o.getUserId()),o.getItemType(),o.getItemName(),String.valueOf(o.getPayAmount()),
                    String.valueOf(refund),String.valueOf(o.getPayAmount()-refund),o.getStatus(),String.valueOf(o.getPaidAt()));
        }
        byte[] bom={(byte)0xEF,(byte)0xBB,(byte)0xBF}; byte[] body=text.toString().getBytes(StandardCharsets.UTF_8);
        byte[] result=new byte[bom.length+body.length]; System.arraycopy(bom,0,result,0,bom.length); System.arraycopy(body,0,result,bom.length,body.length);
        return result;
    }
    private void row(StringBuilder out,String... values){for(int i=0;i<values.length;i++){if(i>0)out.append(',');out.append('"').append(values[i]==null?"":values[i].replace("\"","\"\"")).append('"');}out.append("\r\n");}
}
