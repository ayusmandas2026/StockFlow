package com.stockflow.transfer.entity;

import com.stockflow.common.entity.BaseAuditableEntity;
import com.stockflow.warehouse.entity.Warehouse;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "warehouse_transfers")
public class WarehouseTransfer extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transfer_number", nullable = false, unique = true, length = 64)
    private String transferNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_warehouse_id", nullable = false)
    private Warehouse sourceWarehouse;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "destination_warehouse_id", nullable = false)
    private Warehouse destinationWarehouse;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private TransferStatus status = TransferStatus.DRAFT;

    @Column(name = "requested_by_user_id")
    private Long requestedByUserId;

    @Column(name = "requested_by_email", nullable = false, length = 255)
    private String requestedByEmail;

    @Column(name = "approved_by_user_id")
    private Long approvedByUserId;

    @Column(name = "approved_by_email", length = 255)
    private String approvedByEmail;

    @Column(name = "dispatched_by_user_id")
    private Long dispatchedByUserId;

    @Column(name = "dispatched_by_email", length = 255)
    private String dispatchedByEmail;

    @Column(name = "received_by_user_id")
    private Long receivedByUserId;

    @Column(name = "received_by_email", length = 255)
    private String receivedByEmail;

    @Column(name = "transfer_date", nullable = false)
    private LocalDate transferDate;

    @Column(name = "expected_arrival_date")
    private LocalDate expectedArrivalDate;

    @Column(name = "dispatch_date")
    private LocalDate dispatchDate;

    @Column(name = "receipt_date")
    private LocalDate receiptDate;

    @Column(name = "notes", length = 1000)
    private String notes;

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @OneToMany(mappedBy = "transfer", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<WarehouseTransferItem> items = new ArrayList<>();

    protected WarehouseTransfer() {
    }

    public WarehouseTransfer(
            String transferNumber,
            Warehouse sourceWarehouse,
            Warehouse destinationWarehouse,
            LocalDate transferDate,
            LocalDate expectedArrivalDate,
            String notes,
            Long requestedByUserId,
            String requestedByEmail
    ) {
        this.transferNumber = transferNumber;
        this.sourceWarehouse = sourceWarehouse;
        this.destinationWarehouse = destinationWarehouse;
        this.transferDate = transferDate;
        this.expectedArrivalDate = expectedArrivalDate;
        this.notes = notes;
        this.requestedByUserId = requestedByUserId;
        this.requestedByEmail = requestedByEmail;
        this.status = TransferStatus.DRAFT;
    }

    public Long getId() {
        return id;
    }

    public String getTransferNumber() {
        return transferNumber;
    }

    public Warehouse getSourceWarehouse() {
        return sourceWarehouse;
    }

    public Warehouse getDestinationWarehouse() {
        return destinationWarehouse;
    }

    public TransferStatus getStatus() {
        return status;
    }

    public Long getRequestedByUserId() {
        return requestedByUserId;
    }

    public String getRequestedByEmail() {
        return requestedByEmail;
    }

    public Long getApprovedByUserId() {
        return approvedByUserId;
    }

    public String getApprovedByEmail() {
        return approvedByEmail;
    }

    public Long getDispatchedByUserId() {
        return dispatchedByUserId;
    }

    public String getDispatchedByEmail() {
        return dispatchedByEmail;
    }

    public Long getReceivedByUserId() {
        return receivedByUserId;
    }

    public String getReceivedByEmail() {
        return receivedByEmail;
    }

    public LocalDate getTransferDate() {
        return transferDate;
    }

    public LocalDate getExpectedArrivalDate() {
        return expectedArrivalDate;
    }

    public LocalDate getDispatchDate() {
        return dispatchDate;
    }

    public LocalDate getReceiptDate() {
        return receiptDate;
    }

    public String getNotes() {
        return notes;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public List<WarehouseTransferItem> getItems() {
        return items;
    }

    public void updateDraftHeader(
            Warehouse sourceWarehouse,
            Warehouse destinationWarehouse,
            LocalDate transferDate,
            LocalDate expectedArrivalDate,
            String notes
    ) {
        this.sourceWarehouse = sourceWarehouse;
        this.destinationWarehouse = destinationWarehouse;
        this.transferDate = transferDate;
        this.expectedArrivalDate = expectedArrivalDate;
        this.notes = notes;
    }

    public void replaceItems(List<WarehouseTransferItem> newItems) {
        this.items.clear();
        for (WarehouseTransferItem item : newItems) {
            item.attachTo(this);
            this.items.add(item);
        }
    }

    public void setStatus(TransferStatus status) {
        this.status = status;
    }

    public void markApproved(Long userId, String email) {
        this.status = TransferStatus.APPROVED;
        this.approvedByUserId = userId;
        this.approvedByEmail = email;
    }

    public void markDispatched(Long userId, String email, LocalDate dispatchDate) {
        this.status = TransferStatus.IN_TRANSIT;
        this.dispatchedByUserId = userId;
        this.dispatchedByEmail = email;
        this.dispatchDate = dispatchDate;
    }

    public void markReceived(Long userId, String email, LocalDate receiptDate, boolean fullyReceived) {
        this.status = fullyReceived ? TransferStatus.RECEIVED : TransferStatus.PARTIALLY_RECEIVED;
        this.receivedByUserId = userId;
        this.receivedByEmail = email;
        this.receiptDate = receiptDate;
    }

    public void markCancelled(String reason) {
        this.status = TransferStatus.CANCELLED;
        this.cancellationReason = reason;
    }
}
