package com.stockflow.warehouse.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stockflow.common.audit.AuditLogService;
import com.stockflow.common.exception.ConflictException;
import com.stockflow.security.UserPrincipal;
import com.stockflow.warehouse.dto.WarehouseRequest;
import com.stockflow.warehouse.dto.WarehouseResponse;
import com.stockflow.warehouse.entity.Warehouse;
import com.stockflow.warehouse.mapper.WarehouseMapper;
import com.stockflow.warehouse.repository.WarehouseRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class WarehouseServiceTest {

    @Mock
    private WarehouseRepository warehouseRepository;

    @Mock
    private AuditLogService audit;

    private WarehouseService warehouseService;
    private UserPrincipal actor;

    @BeforeEach
    void setUp() {
        warehouseService = new WarehouseService(warehouseRepository, new WarehouseMapper(), audit);
        actor = new UserPrincipal(1L, "inv@stockflow.local", "hash", "Inv Manager", true, List.of());
    }

    @Test
    void createNormalizesCodeAndSavesWarehouse() {
        when(warehouseRepository.existsByCodeIgnoreCase("WH-NORTH")).thenReturn(false);
        when(warehouseRepository.save(any(Warehouse.class))).thenAnswer(inv -> {
            Warehouse saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 1L);
            return saved;
        });

        WarehouseResponse response = warehouseService.create(
                new WarehouseRequest("  wh-north ", "North Hub", "100 Main", "NYC", "NY", "10001", true),
                actor
        );

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.code()).isEqualTo("WH-NORTH");
        assertThat(response.name()).isEqualTo("North Hub");
        assertThat(response.active()).isTrue();
    }

    @Test
    void createRejectsDuplicateCode() {
        when(warehouseRepository.existsByCodeIgnoreCase("WH-DUP")).thenReturn(true);

        assertThatThrownBy(() -> warehouseService.create(
                new WarehouseRequest("wh-dup", "Dup Hub", null, null, null, null, true), actor
        )).isInstanceOf(ConflictException.class);
        verify(warehouseRepository, never()).save(any());
    }
}
