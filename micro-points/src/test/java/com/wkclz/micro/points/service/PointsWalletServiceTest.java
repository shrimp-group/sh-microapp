package com.wkclz.micro.points.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.points.bean.entity.PointsWallet;
import com.wkclz.micro.points.mapper.PointsWalletMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 积分钱包服务单元测试（mock Mapper）
 * 覆盖：按需创建钱包（含并发唯一索引冲突）、累加可用、冻结、释放冻结的余额校验与乐观锁冲突
 * <p>
 * mapper 字段声明在 BaseService 父类（泛型字段），Mockito @InjectMocks 无法注入，改为手动反射注入
 */
@ExtendWith(MockitoExtension.class)
class PointsWalletServiceTest {

    @Mock
    private PointsWalletMapper mapper;

    private PointsWalletService walletService;

    @BeforeEach
    void setUp() {
        walletService = new PointsWalletService();
        ReflectionTestUtils.setField(walletService, "mapper", mapper);
    }

    private PointsWallet wallet(String available, String frozen, String total, int version) {
        PointsWallet wallet = new PointsWallet();
        wallet.setId(1L);
        wallet.setTenantCode("T001");
        wallet.setUserCode("U001");
        wallet.setAvailablePoints(available == null ? null : new BigDecimal(available));
        wallet.setFrozenPoints(frozen == null ? null : new BigDecimal(frozen));
        wallet.setTotalEarnedPoints(total == null ? null : new BigDecimal(total));
        wallet.setVersion(version);
        return wallet;
    }

    @Test
    void getOrCreateWalletShouldRejectBlankTenantCode() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> walletService.getOrCreateWallet(" ", "U001"));
        assertEquals("租户编码不能为空", ex.getMessage());
    }

    @Test
    void getOrCreateWalletShouldRejectBlankUserCode() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> walletService.getOrCreateWallet("T001", null));
        assertEquals("用户编码不能为空", ex.getMessage());
    }

    @Test
    void getOrCreateWalletShouldReturnExisting() {
        PointsWallet existing = wallet("10.00", "2.00", "12.00", 1);
        when(mapper.selectByUserCode("T001", "U001")).thenReturn(existing);

        PointsWallet result = walletService.getOrCreateWallet("T001", "U001");

        assertSame(existing, result);
    }

    @Test
    void getOrCreateWalletShouldCreateWhenAbsent() {
        when(mapper.selectByUserCode("T001", "U001")).thenReturn(null);

        PointsWallet result = walletService.getOrCreateWallet("T001", "U001");

        assertEquals("T001", result.getTenantCode());
        assertEquals("U001", result.getUserCode());
        assertEquals(0, result.getAvailablePoints().compareTo(BigDecimal.ZERO));
        assertEquals(0, result.getFrozenPoints().compareTo(BigDecimal.ZERO));
        assertEquals(0, result.getTotalEarnedPoints().compareTo(BigDecimal.ZERO));
        verify(mapper).insert(result);
    }

    @Test
    void getOrCreateWalletShouldRequeryOnDuplicateKey() {
        PointsWallet existing = wallet("8.00", "0.00", "8.00", 2);
        when(mapper.selectByUserCode("T001", "U001")).thenReturn(null, existing);
        when(mapper.insert(any(PointsWallet.class))).thenThrow(new DuplicateKeyException("uk conflict"));

        PointsWallet result = walletService.getOrCreateWallet("T001", "U001");

        assertSame(existing, result);
    }

    @Test
    void getOrCreateWalletShouldFailWhenRequeryStillAbsent() {
        when(mapper.selectByUserCode("T001", "U001")).thenReturn(null, null);
        when(mapper.insert(any(PointsWallet.class))).thenThrow(new DuplicateKeyException("uk conflict"));

        ValidationException ex = assertThrows(ValidationException.class,
                () -> walletService.getOrCreateWallet("T001", "U001"));

        assertEquals("钱包创建失败，请重试", ex.getMessage());
    }

    @Test
    void addAvailableShouldUpdateAvailableAndTotal() {
        when(mapper.selectByUserCode("T001", "U001")).thenReturn(wallet("100.00", "5.00", "200.00", 3));
        when(mapper.updatePointsByVersion(eq(1L), any(), any(), any(), anyInt())).thenReturn(1);

        walletService.addAvailable("T001", "U001", new BigDecimal("10.00"));

        ArgumentCaptor<BigDecimal> availableCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        ArgumentCaptor<BigDecimal> frozenCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        ArgumentCaptor<BigDecimal> totalCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        verify(mapper).updatePointsByVersion(eq(1L), availableCaptor.capture(),
                frozenCaptor.capture(), totalCaptor.capture(), eq(3));
        assertEquals(0, availableCaptor.getValue().compareTo(new BigDecimal("110.00")));
        assertEquals(0, frozenCaptor.getValue().compareTo(new BigDecimal("5.00")));
        assertEquals(0, totalCaptor.getValue().compareTo(new BigDecimal("210.00")));
    }

    @Test
    void addAvailableShouldFailOnVersionConflict() {
        when(mapper.selectByUserCode("T001", "U001")).thenReturn(wallet("100.00", "5.00", "200.00", 3));
        when(mapper.updatePointsByVersion(eq(1L), any(), any(), any(), anyInt())).thenReturn(0);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> walletService.addAvailable("T001", "U001", new BigDecimal("10.00")));

        assertEquals("钱包更新冲突，请重试", ex.getMessage());
    }

    @Test
    void freezeShouldRejectInsufficientAvailable() {
        when(mapper.selectByUserCode("T001", "U001")).thenReturn(wallet("5.00", "0.00", "5.00", 1));

        ValidationException ex = assertThrows(ValidationException.class,
                () -> walletService.freeze("T001", "U001", new BigDecimal("10.00")));

        assertEquals("可用积分不足", ex.getMessage());
    }

    @Test
    void freezeShouldMoveAvailableToFrozen() {
        when(mapper.selectByUserCode("T001", "U001")).thenReturn(wallet("100.00", "5.00", "200.00", 3));
        when(mapper.updatePointsByVersion(eq(1L), any(), any(), any(), anyInt())).thenReturn(1);

        walletService.freeze("T001", "U001", new BigDecimal("10.00"));

        ArgumentCaptor<BigDecimal> availableCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        ArgumentCaptor<BigDecimal> frozenCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        verify(mapper).updatePointsByVersion(eq(1L), availableCaptor.capture(),
                frozenCaptor.capture(), eq(new BigDecimal("200.00")), eq(3));
        assertEquals(0, availableCaptor.getValue().compareTo(new BigDecimal("90.00")));
        assertEquals(0, frozenCaptor.getValue().compareTo(new BigDecimal("15.00")));
    }

    @Test
    void freezeShouldFailOnVersionConflict() {
        when(mapper.selectByUserCode("T001", "U001")).thenReturn(wallet("100.00", "5.00", "200.00", 3));
        when(mapper.updatePointsByVersion(eq(1L), any(), any(), any(), anyInt())).thenReturn(0);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> walletService.freeze("T001", "U001", new BigDecimal("10.00")));

        assertEquals("钱包更新冲突，请重试", ex.getMessage());
    }

    @Test
    void releaseFrozenShouldRejectInsufficientFrozen() {
        when(mapper.selectByUserCode("T001", "U001")).thenReturn(wallet("10.00", "5.00", "20.00", 1));

        ValidationException ex = assertThrows(ValidationException.class,
                () -> walletService.releaseFrozen("T001", "U001", new BigDecimal("10.00")));

        assertEquals("冻结积分不足", ex.getMessage());
    }

    @Test
    void releaseFrozenShouldDecreaseFrozen() {
        when(mapper.selectByUserCode("T001", "U001")).thenReturn(wallet("10.00", "5.00", "20.00", 3));
        when(mapper.updatePointsByVersion(eq(1L), any(), any(), any(), anyInt())).thenReturn(1);

        walletService.releaseFrozen("T001", "U001", new BigDecimal("5.00"));

        ArgumentCaptor<BigDecimal> availableCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        ArgumentCaptor<BigDecimal> frozenCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        verify(mapper).updatePointsByVersion(eq(1L), availableCaptor.capture(),
                frozenCaptor.capture(), eq(new BigDecimal("20.00")), eq(3));
        assertEquals(0, availableCaptor.getValue().compareTo(new BigDecimal("10.00")));
        assertEquals(0, frozenCaptor.getValue().compareTo(BigDecimal.ZERO));
    }

    @Test
    void releaseFrozenShouldFailOnVersionConflict() {
        when(mapper.selectByUserCode("T001", "U001")).thenReturn(wallet("10.00", "5.00", "20.00", 3));
        when(mapper.updatePointsByVersion(eq(1L), any(), any(), any(), anyInt())).thenReturn(0);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> walletService.releaseFrozen("T001", "U001", new BigDecimal("5.00")));

        assertEquals("钱包更新冲突，请重试", ex.getMessage());
    }

}
