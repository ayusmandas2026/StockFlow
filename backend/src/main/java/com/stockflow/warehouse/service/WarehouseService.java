package com.stockflow.warehouse.service;

import com.stockflow.common.audit.AuditLogService;
import com.stockflow.common.exception.ConflictException;
import com.stockflow.common.exception.ResourceNotFoundException;
import com.stockflow.security.UserPrincipal;
import com.stockflow.warehouse.dto.WarehouseRequest;
import com.stockflow.warehouse.dto.WarehouseResponse;
import com.stockflow.warehouse.dto.WarehouseStatusRequest;
import com.stockflow.warehouse.entity.Warehouse;
import com.stockflow.warehouse.mapper.WarehouseMapper;
import com.stockflow.warehouse.repository.WarehouseRepository;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WarehouseService {

    private final WarehouseRepository warehouseRepository;
    private final WarehouseMapper mapper;
    private final AuditLogService audit;

    public WarehouseService(
            WarehouseRepository warehouseRepository,
            WarehouseMapper mapper,
            AuditLogService audit
    ) {
        this.warehouseRepository = warehouseRepository;
        this.mapper = mapper;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Page<WarehouseResponse> listWarehouses(Boolean active, Pageable pageable) {
        Page<Warehouse> page = active == null
                ? warehouseRepository.findAll(pageable)
                : warehouseRepository.findByActive(active, pageable);
        return page.map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public WarehouseResponse getById(Long id) {
        return mapper.toResponse(loadWarehouse(id));
    }

    @Transactional
    public WarehouseResponse create(WarehouseRequest request, UserPrincipal actor) {
        String normalizedCode = normalizeCode(request.code());
        if (warehouseRepository.existsByCodeIgnoreCase(normalizedCode)) {
            throw new ConflictException("Warehouse code already exists: " + normalizedCode);
        }
        boolean active = request.active() == null || request.active();
        Warehouse saved = warehouseRepository.save(new Warehouse(
                normalizedCode,
                request.name().trim(),
                trimOrNull(request.address()),
                trimOrNull(request.city()),
                trimOrNull(request.state()),
                trimOrNull(request.postalCode()),
                active
        ));
        audit.record(actor.getId(), actor.getEmail(), "WAREHOUSE_CREATED",
                "WAREHOUSE", String.valueOf(saved.getId()), "code=" + saved.getCode());
        return mapper.toResponse(saved);
    }

    @Transactional
    public WarehouseResponse update(Long id, WarehouseRequest request, UserPrincipal actor) {
        Warehouse warehouse = loadWarehouse(id);
        String normalizedCode = normalizeCode(request.code());
        if (warehouseRepository.existsByCodeIgnoreCaseAndIdNot(normalizedCode, id)) {
            throw new ConflictException("Warehouse code already exists: " + normalizedCode);
        }
        warehouse.updateDetails(
                normalizedCode,
                request.name().trim(),
                trimOrNull(request.address()),
                trimOrNull(request.city()),
                trimOrNull(request.state()),
                trimOrNull(request.postalCode())
        );
        if (request.active() != null) {
            warehouse.setActive(request.active());
        }
        Warehouse saved = warehouseRepository.save(warehouse);
        audit.record(actor.getId(), actor.getEmail(), "WAREHOUSE_UPDATED",
                "WAREHOUSE", String.valueOf(saved.getId()), "code=" + saved.getCode());
        return mapper.toResponse(saved);
    }

    @Transactional
    public WarehouseResponse updateStatus(Long id, WarehouseStatusRequest request, UserPrincipal actor) {
        Warehouse warehouse = loadWarehouse(id);
        warehouse.setActive(request.active());
        Warehouse saved = warehouseRepository.save(warehouse);
        audit.record(actor.getId(), actor.getEmail(), "WAREHOUSE_STATUS_UPDATED",
                "WAREHOUSE", String.valueOf(saved.getId()), "active=" + request.active());
        return mapper.toResponse(saved);
    }

    private Warehouse loadWarehouse(Long id) {
        return warehouseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse", id));
    }

    private String normalizeCode(String raw) {
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    private String trimOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
