package com.algoviz.commerce.service;

import com.algoviz.commerce.mapper.CoinAccountMapper;
import com.algoviz.common.enums.ErrorCode;
import com.algoviz.common.exception.BusinessException;
import com.algoviz.entity.OJProblem;
import com.algoviz.entity.OJSolution;
import com.algoviz.mapper.OJProblemMapper;
import com.algoviz.mapper.OJSolutionMapper;
import com.algoviz.mapper.UserMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.HashMap;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CoinAccountServiceTest {
    @Mock CoinAccountMapper coinMapper;
    @Mock UserMapper userMapper;
    @Mock OJProblemMapper problemMapper;
    @Mock OJSolutionMapper solutionMapper;
    @InjectMocks CoinAccountService service;

    @Test
    void firstAcGrantsDifficultyRewardOnlyOnce() {
        OJProblem problem=new OJProblem();
        problem.setId(7L);problem.setTitle("困难题");problem.setDifficulty("hard");
        when(problemMapper.getProblemById(7L)).thenReturn(problem);
        when(coinMapper.insertLedger(3L,"FIRST_AC","7",15,"首次通过《困难题》")).thenReturn(1,0);
        when(userMapper.updateCoins(3,15)).thenReturn(1);

        assertEquals(15,service.grantFirstAc(3L,7L));
        assertEquals(0,service.grantFirstAc(3L,7L));
        verify(userMapper,times(1)).updateCoins(3,15);
    }

    @Test
    void successfulTipMovesCoinsBetweenUsers() {
        OJSolution solution=new OJSolution();
        solution.setId(9L);solution.setUserId(2L);solution.setStatus("PUBLISHED");
        when(coinMapper.findTransferForUpdate("request-001")).thenReturn(null);
        when(solutionMapper.selectById(9L)).thenReturn(solution);
        when(coinMapper.insertLedger(anyLong(),anyString(),anyString(),anyInt(),anyString())).thenReturn(1);
        when(userMapper.deductCoins(1,20)).thenReturn(1);
        when(userMapper.updateCoins(2,20)).thenReturn(1);
        when(coinMapper.findTransfer("request-001")).thenReturn(transfer(1L,9L,20));

        Map<String,Object> result=service.tip(1L,9L,20,"request-001");

        assertEquals(false,result.get("idempotent"));
        verify(userMapper).deductCoins(1,20);
        verify(userMapper).updateCoins(2,20);
        verify(coinMapper).insertTransfer("request-001",1L,2L,"SOLUTION",9L,20);
    }

    @Test
    void repeatedTipDoesNotMoveCoinsAgain() {
        when(coinMapper.findTransferForUpdate("request-001")).thenReturn(transfer(1L,9L,20));

        Map<String,Object> result=service.tip(1L,9L,20,"request-001");

        assertEquals(true,result.get("idempotent"));
        verifyNoInteractions(solutionMapper,userMapper);
        verify(coinMapper,never()).insertTransfer(anyString(),anyLong(),anyLong(),anyString(),anyLong(),anyInt());
    }

    @Test
    void selfTipIsRejected() {
        OJSolution solution=new OJSolution();
        solution.setId(9L);solution.setUserId(1L);solution.setStatus("PUBLISHED");
        when(coinMapper.findTransferForUpdate("request-self")).thenReturn(null);
        when(solutionMapper.selectById(9L)).thenReturn(solution);

        BusinessException error=assertThrows(BusinessException.class,
                ()->service.tip(1L,9L,10,"request-self"));

        assertEquals(ErrorCode.BAD_REQUEST.getCode(),error.getCode());
        assertEquals("不能打赏自己的题解",error.getMessage());
        verifyNoInteractions(userMapper);
        verify(coinMapper,never()).insertTransfer(anyString(),anyLong(),anyLong(),anyString(),anyLong(),anyInt());
    }

    @Test
    void requestIdCannotBeReusedForAnotherTip() {
        when(coinMapper.findTransferForUpdate("request-001")).thenReturn(transfer(1L,9L,20));

        assertThrows(IllegalStateException.class,()->service.tip(1L,10L,20,"request-001"));
        verifyNoInteractions(solutionMapper,userMapper);
    }

    private Map<String,Object> transfer(Long senderId,Long solutionId,int amount) {
        Map<String,Object> row=new HashMap<>();
        row.put("sender_id",senderId);row.put("target_id",solutionId);row.put("target_type","SOLUTION");row.put("amount",amount);
        return row;
    }
}
