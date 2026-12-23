package com.stockflow.inventory.mapper;

import com.stockflow.catalog.entity.Product;
import com.stockflow.inventory.dto.InventoryBalanceResponse;
import com.stockflow.inventory.dto.StockMovementResponse;
import com.stockflow.inventory.entity.InventoryBalance;
import com.stockflow.inventory.entity.StockMovement;
import com.stockflow.warehouse.entity.Warehouse;
import org.springframework.stereotype.Component;

@Component
public class InventoryMapper {

    public InventoryBalanceResponse toResponse(InventoryBalance balance) {
        Product product = balance.getProduct();
        Warehouse warehouse = balance.getWarehouse();
        int available = balance.getAvailableQty();
        boolean lowStock = available <= product.getReorderLevel();
        return new InventoryBalanceResponse(
                balance.getId(),
                product.getId(),
                product.getSku(),
                product.getName(),
                warehouse.getId(),
                warehouse.getCode(),
                warehouse.getName(),
                balance.getOnHandQty(),
                balance.getReservedQty(),
                available,
                product.getReorderLevel(),
                lowStock,
                balance.getUpdatedAt()
        );
    }

    public StockMovementResponse toResponse(StockMovement movement) {
        Product product = movement.getProduct();
        Warehouse warehouse = movement.getWarehouse();
        return new StockMovementResponse(
                movement.getId(),
                product.getId(),
                product.getSku(),
                product.getName(),
                warehouse.getId(),
                warehouse.getCode(),
                warehouse.getName(),
                movement.getMovementType(),
                movement.getQuantity(),
                movement.getPreviousOnHandQty(),
                movement.getNewOnHandQty(),
                movement.getReason(),
                movement.getReferenceNumber(),
                movement.getIdempotencyKey(),
                movement.getPerformedByUserId(),
                movement.getPerformedByEmail(),
                movement.getCreatedAt()
        );
    }
}
