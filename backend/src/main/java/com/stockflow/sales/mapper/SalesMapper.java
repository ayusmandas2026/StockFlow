package com.stockflow.sales.mapper;

import com.stockflow.sales.dto.CustomerResponse;
import com.stockflow.sales.dto.SalesOrderHistoryResponse;
import com.stockflow.sales.dto.SalesOrderItemResponse;
import com.stockflow.sales.dto.SalesOrderResponse;
import com.stockflow.sales.entity.Customer;
import com.stockflow.sales.entity.SalesOrder;
import com.stockflow.sales.entity.SalesOrderHistory;
import com.stockflow.sales.entity.SalesOrderItem;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class SalesMapper {

    public CustomerResponse toResponse(Customer c) {
        return new CustomerResponse(
                c.getId(),
                c.getCode(),
                c.getName(),
                c.getCustomerType(),
                c.getEmail(),
                c.getPhone(),
                c.getBillingAddress(),
                c.getShippingAddress(),
                c.getCity(),
                c.getState(),
                c.getCountry(),
                c.getPostalCode(),
                c.getGstin(),
                c.isActive(),
                c.getCreatedAt(),
                c.getUpdatedAt()
        );
    }

    public SalesOrderResponse toResponse(SalesOrder so) {
        List<SalesOrderItemResponse> itemResponses = so.getItems().stream()
                .map(this::toItemResponse)
                .toList();
        return new SalesOrderResponse(
                so.getId(),
                so.getSoNumber(),
                so.getCustomer().getId(),
                so.getCustomer().getCode(),
                so.getCustomer().getName(),
                so.getWarehouse().getId(),
                so.getWarehouse().getCode(),
                so.getWarehouse().getName(),
                so.getOrderDate(),
                so.getExpectedDeliveryDate(),
                so.getStatus(),
                so.getSubtotal(),
                so.getDiscountAmount(),
                so.getTaxAmount(),
                so.getTotalAmount(),
                so.getNotes(),
                so.getCancellationReason(),
                so.getCreatedByUserId(),
                so.getCreatedByEmail(),
                so.getConfirmedByUserId(),
                so.getConfirmedByEmail(),
                so.getConfirmedAt(),
                so.getFulfilledByUserId(),
                so.getFulfilledByEmail(),
                so.getFulfilledAt(),
                itemResponses,
                so.getCreatedAt(),
                so.getUpdatedAt()
        );
    }

    public SalesOrderItemResponse toItemResponse(SalesOrderItem item) {
        return new SalesOrderItemResponse(
                item.getId(),
                item.getProduct().getId(),
                item.getProduct().getSku(),
                item.getProduct().getName(),
                item.getOrderedQty(),
                item.getReservedQty(),
                item.getFulfilledQty(),
                item.getRemainingToFulfilQty(),
                item.getUnitSellingPrice(),
                item.getDiscountAmount(),
                item.getTaxRate(),
                item.getLineTotal()
        );
    }

    public SalesOrderHistoryResponse toResponse(SalesOrderHistory h) {
        return new SalesOrderHistoryResponse(
                h.getId(),
                h.getSalesOrderId(),
                h.getFromStatus(),
                h.getToStatus(),
                h.getAction(),
                h.getNotes(),
                h.getPerformedByUserId(),
                h.getPerformedByEmail(),
                h.getCreatedAt()
        );
    }
}
