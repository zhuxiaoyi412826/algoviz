package com.algoviz.commerce.service;

import com.algoviz.commerce.mapper.EntitlementMapper;
import com.algoviz.commerce.mapper.MembershipMapper;
import com.algoviz.mapper.LearningPathMapper;
import com.algoviz.mapper.OJProblemMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EntitlementServiceTest {
    @Mock MembershipMapper membershipMapper;
    @Mock EntitlementMapper entitlementMapper;
    @Mock OJProblemMapper problemMapper;
    @Mock LearningPathMapper pathMapper;
    @InjectMocks EntitlementService service;

    @Test
    void booleanVipFlagSupportsLockedAndPermanentlyUnlockedPaths() {
        when(pathMapper.findPublishedPath(3L)).thenReturn(Map.of("isVip",true));
        when(membershipMapper.findActive(3L)).thenReturn(null);
        when(entitlementMapper.countActive(3L,"PATH",3L)).thenReturn(0,1);

        assertFalse(service.hasPathAccess(3L,3L));
        assertTrue(service.hasPathAccess(3L,3L));
    }

    @Test
    void falseBooleanVipFlagAllowsPublicPath() {
        when(pathMapper.findPublishedPath(3L)).thenReturn(Map.of("isVip",false));

        assertTrue(service.hasPathAccess(null,3L));
    }
}
