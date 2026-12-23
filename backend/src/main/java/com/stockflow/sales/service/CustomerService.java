package com.stockflow.sales.service;

import com.stockflow.common.audit.AuditLogService;
import com.stockflow.common.exception.ConflictException;
import com.stockflow.common.exception.ResourceNotFoundException;
import com.stockflow.sales.dto.CustomerRequest;
import com.stockflow.sales.dto.CustomerResponse;
import com.stockflow.sales.dto.CustomerStatusRequest;
import com.stockflow.sales.entity.Customer;
import com.stockflow.sales.entity.CustomerType;
import com.stockflow.sales.mapper.SalesMapper;
import com.stockflow.sales.repository.CustomerRepository;
import com.stockflow.sales.repository.SalesOrderRepository;
import com.stockflow.security.UserPrincipal;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final SalesOrderRepository salesOrderRepository;
    private final SalesMapper mapper;
    private final AuditLogService audit;

    public CustomerService(
            CustomerRepository customerRepository,
            SalesOrderRepository salesOrderRepository,
            SalesMapper mapper,
            AuditLogService audit
    ) {
        this.customerRepository = customerRepository;
        this.salesOrderRepository = salesOrderRepository;
        this.mapper = mapper;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Page<CustomerResponse> listCustomers(
            String search,
            CustomerType customerType,
            Boolean active,
            Pageable pageable
    ) {
        return customerRepository.search(trimOrNull(search), customerType, active, pageable)
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public CustomerResponse getById(Long id) {
        return mapper.toResponse(loadCustomer(id));
    }

    @Transactional
    public CustomerResponse create(CustomerRequest request, UserPrincipal actor) {
        String normalizedCode = normalizeCode(request.code());
        if (customerRepository.existsByCodeIgnoreCase(normalizedCode)) {
            throw new ConflictException("Customer code already exists: " + normalizedCode);
        }
        boolean active = request.active() == null || request.active();
        Customer saved = customerRepository.save(new Customer(
                normalizedCode,
                request.name().trim(),
                request.customerType(),
                request.email().trim().toLowerCase(Locale.ROOT),
                trimOrNull(request.phone()),
                trimOrNull(request.billingAddress()),
                trimOrNull(request.shippingAddress()),
                trimOrNull(request.city()),
                trimOrNull(request.state()),
                trimOrNull(request.country()),
                trimOrNull(request.postalCode()),
                trimOrNull(request.gstin()),
                active
        ));
        audit.record(actor.getId(), actor.getEmail(), "CUSTOMER_CREATED",
                "CUSTOMER", String.valueOf(saved.getId()), "code=" + saved.getCode());
        return mapper.toResponse(saved);
    }

    @Transactional
    public CustomerResponse update(Long id, CustomerRequest request, UserPrincipal actor) {
        Customer customer = loadCustomer(id);
        String normalizedCode = normalizeCode(request.code());
        if (customerRepository.existsByCodeIgnoreCaseAndIdNot(normalizedCode, id)) {
            throw new ConflictException("Customer code already exists: " + normalizedCode);
        }
        customer.updateDetails(
                normalizedCode,
                request.name().trim(),
                request.customerType(),
                request.email().trim().toLowerCase(Locale.ROOT),
                trimOrNull(request.phone()),
                trimOrNull(request.billingAddress()),
                trimOrNull(request.shippingAddress()),
                trimOrNull(request.city()),
                trimOrNull(request.state()),
                trimOrNull(request.country()),
                trimOrNull(request.postalCode()),
                trimOrNull(request.gstin())
        );
        if (request.active() != null) {
            customer.setActive(request.active());
        }
        Customer saved = customerRepository.save(customer);
        audit.record(actor.getId(), actor.getEmail(), "CUSTOMER_UPDATED",
                "CUSTOMER", String.valueOf(saved.getId()), "code=" + saved.getCode());
        return mapper.toResponse(saved);
    }

    @Transactional
    public CustomerResponse updateStatus(Long id, CustomerStatusRequest request, UserPrincipal actor) {
        Customer customer = loadCustomer(id);
        customer.setActive(request.active());
        Customer saved = customerRepository.save(customer);
        audit.record(actor.getId(), actor.getEmail(), "CUSTOMER_STATUS_UPDATED",
                "CUSTOMER", String.valueOf(saved.getId()), "active=" + request.active());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(Long id, UserPrincipal actor) {
        Customer customer = loadCustomer(id);
        if (salesOrderRepository.existsByCustomerId(id)) {
            throw new ConflictException("Cannot delete customer referenced by sales orders; deactivate instead");
        }
        customerRepository.delete(customer);
        audit.record(actor.getId(), actor.getEmail(), "CUSTOMER_DELETED",
                "CUSTOMER", String.valueOf(id), "code=" + customer.getCode());
    }

    private Customer loadCustomer(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", id));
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
