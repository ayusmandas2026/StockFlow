package com.stockflow.sales.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stockflow.common.audit.AuditLogService;
import com.stockflow.common.exception.ConflictException;
import com.stockflow.sales.dto.CustomerRequest;
import com.stockflow.sales.dto.CustomerResponse;
import com.stockflow.sales.entity.Customer;
import com.stockflow.sales.entity.CustomerType;
import com.stockflow.sales.mapper.SalesMapper;
import com.stockflow.sales.repository.CustomerRepository;
import com.stockflow.sales.repository.SalesOrderRepository;
import com.stockflow.security.UserPrincipal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private SalesOrderRepository salesOrderRepository;

    @Mock
    private AuditLogService audit;

    private CustomerService customerService;
    private UserPrincipal actor;

    @BeforeEach
    void setUp() {
        customerService = new CustomerService(customerRepository, salesOrderRepository, new SalesMapper(), audit);
        actor = new UserPrincipal(1L, "sales@stockflow.local", "hash", "Sales Manager", true, List.of());
    }

    @Test
    void createNormalizesCodeAndEmail() {
        when(customerRepository.existsByCodeIgnoreCase("CUST-1")).thenReturn(false);
        when(customerRepository.save(any(Customer.class))).thenAnswer(inv -> {
            Customer saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 10L);
            return saved;
        });

        CustomerResponse res = customerService.create(new CustomerRequest(
                "  cust-1 ", "Acme Buyer", CustomerType.BUSINESS, "  BUYER@ACME.TEST ", "555-0200",
                "1 Bill St", "1 Ship St", "Austin", "TX", "US", "78701", "GST999", true
        ), actor);

        assertThat(res.id()).isEqualTo(10L);
        assertThat(res.code()).isEqualTo("CUST-1");
        assertThat(res.email()).isEqualTo("buyer@acme.test");
        assertThat(res.customerType()).isEqualTo(CustomerType.BUSINESS);
    }

    @Test
    void createRejectsDuplicateCode() {
        when(customerRepository.existsByCodeIgnoreCase("CUST-DUP")).thenReturn(true);

        assertThatThrownBy(() -> customerService.create(new CustomerRequest(
                "cust-dup", "Dup", CustomerType.INDIVIDUAL, "d@test.local", null,
                null, null, null, null, null, null, null, true
        ), actor)).isInstanceOf(ConflictException.class);
        verify(customerRepository, never()).save(any());
    }

    @Test
    void deleteBlocksCustomerReferencedBySalesOrders() {
        Customer c = new Customer("CUST-2", "Ref", CustomerType.BUSINESS, "r@test.local", null,
                null, null, null, null, null, null, null, true);
        ReflectionTestUtils.setField(c, "id", 2L);
        when(customerRepository.findById(2L)).thenReturn(Optional.of(c));
        when(salesOrderRepository.existsByCustomerId(2L)).thenReturn(true);

        assertThatThrownBy(() -> customerService.delete(2L, actor))
                .isInstanceOf(ConflictException.class);
        verify(customerRepository, never()).delete(any());
    }
}
