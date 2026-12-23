export type RoleName =
  | 'ADMIN'
  | 'INVENTORY_MANAGER'
  | 'PROCUREMENT_MANAGER'
  | 'SALES_MANAGER';

export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
  timestamp: string;
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export interface FieldErrorDetail {
  field: string;
  message: string;
  rejectedValue?: unknown;
}

export interface ApiErrorResponse {
  success: false;
  status: number;
  errorCode: string;
  message: string;
  path?: string;
  fieldErrors?: FieldErrorDetail[];
  timestamp?: string;
}

export interface UserResponse {
  id: number;
  email: string;
  fullName: string;
  enabled: boolean;
  roles: RoleName[];
  createdAt: string;
  updatedAt: string;
}

export interface AuthTokenResponse {
  accessToken: string;
  tokenType: string;
  expiresAt: string;
  user: UserResponse;
}

export interface CategoryResponse {
  id: number;
  name: string;
  description?: string;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface ProductResponse {
  id: number;
  sku: string;
  name: string;
  description?: string;
  categoryId: number;
  categoryName: string;
  unitOfMeasure: string;
  costPrice: number;
  sellingPrice: number;
  reorderLevel: number;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface WarehouseResponse {
  id: number;
  code: string;
  name: string;
  address?: string;
  city?: string;
  state?: string;
  postalCode?: string;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface InventoryBalanceResponse {
  id: number;
  productId: number;
  productSku: string;
  productName: string;
  warehouseId: number;
  warehouseCode: string;
  warehouseName: string;
  onHandQty: number;
  reservedQty: number;
  availableQty: number;
  reorderLevel: number;
  lowStock: boolean;
  updatedAt: string;
}

export type MovementType =
  | 'INITIAL_STOCK'
  | 'ADJUSTMENT_IN'
  | 'ADJUSTMENT_OUT'
  | 'PURCHASE_RECEIPT'
  | 'SALES_FULFILMENT'
  | 'TRANSFER_OUT'
  | 'TRANSFER_IN';

export interface StockMovementResponse {
  id: number;
  productId: number;
  productSku: string;
  productName: string;
  warehouseId: number;
  warehouseCode: string;
  warehouseName: string;
  movementType: MovementType;
  quantity: number;
  previousOnHandQty: number;
  newOnHandQty: number;
  reason: string;
  referenceNumber?: string;
  idempotencyKey?: string;
  performedByUserId?: number;
  performedByEmail: string;
  createdAt: string;
}

export type StockReservationStatus =
  | 'ACTIVE'
  | 'PARTIALLY_FULFILLED'
  | 'FULFILLED'
  | 'RELEASED';

export interface StockReservationResponse {
  id: number;
  salesOrderId: number;
  salesOrderNumber: string;
  salesOrderItemId: number;
  productId: number;
  productSku: string;
  productName: string;
  warehouseId: number;
  warehouseCode: string;
  reservedQty: number;
  fulfilledQty: number;
  outstandingQty: number;
  status: StockReservationStatus;
  createdAt: string;
  updatedAt: string;
}

export interface SupplierResponse {
  id: number;
  code: string;
  companyName: string;
  contactPerson?: string;
  email: string;
  phone?: string;
  address?: string;
  city?: string;
  state?: string;
  country?: string;
  postalCode?: string;
  gstin?: string;
  paymentTerms?: string;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface SupplierProductResponse {
  id: number;
  supplierId: number;
  supplierCode: string;
  productId: number;
  productSku: string;
  productName: string;
  supplierProductCode?: string;
  unitPurchasePrice: number;
  minOrderQty: number;
  leadTimeDays: number;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export type PurchaseOrderStatus =
  | 'DRAFT'
  | 'PENDING_APPROVAL'
  | 'APPROVED'
  | 'PARTIALLY_RECEIVED'
  | 'RECEIVED'
  | 'REJECTED'
  | 'CANCELLED';

export interface PurchaseOrderItemResponse {
  id: number;
  productId: number;
  productSku: string;
  productName: string;
  orderedQty: number;
  receivedQty: number;
  outstandingQty: number;
  unitPrice: number;
  taxRate: number;
  lineTotal: number;
}

export interface PurchaseOrderResponse {
  id: number;
  poNumber: string;
  supplierId: number;
  supplierCode: string;
  supplierName: string;
  warehouseId: number;
  warehouseCode: string;
  warehouseName: string;
  orderDate: string;
  expectedDeliveryDate?: string;
  status: PurchaseOrderStatus;
  subtotal: number;
  taxAmount: number;
  totalAmount: number;
  notes?: string;
  rejectionReason?: string;
  cancellationReason?: string;
  createdByUserId?: number;
  createdByEmail: string;
  approvedByUserId?: number;
  approvedByEmail?: string;
  approvedAt?: string;
  items: PurchaseOrderItemResponse[];
  createdAt: string;
  updatedAt: string;
}

export interface GoodsReceiptItemResponse {
  id: number;
  productId: number;
  productSku: string;
  productName: string;
  orderedQty: number;
  previouslyReceivedQty: number;
  newlyReceivedQty: number;
  unitPrice: number;
}

export interface GoodsReceiptResponse {
  id: number;
  receiptNumber: string;
  purchaseOrderId: number;
  poNumber: string;
  warehouseId: number;
  warehouseCode: string;
  receivedDate: string;
  receivedByUserId?: number;
  receivedByEmail: string;
  supplierDeliveryReference?: string;
  idempotencyKey?: string;
  notes?: string;
  items: GoodsReceiptItemResponse[];
  createdAt: string;
}

export type CustomerType = 'INDIVIDUAL' | 'BUSINESS';

export interface CustomerResponse {
  id: number;
  code: string;
  name: string;
  customerType: CustomerType;
  email: string;
  phone?: string;
  billingAddress?: string;
  shippingAddress?: string;
  city?: string;
  state?: string;
  country?: string;
  postalCode?: string;
  gstin?: string;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export type SalesOrderStatus =
  | 'DRAFT'
  | 'PENDING_CONFIRMATION'
  | 'CONFIRMED'
  | 'PARTIALLY_FULFILLED'
  | 'FULFILLED'
  | 'CANCELLED';

export interface SalesOrderItemResponse {
  id: number;
  productId: number;
  productSku: string;
  productName: string;
  orderedQty: number;
  reservedQty: number;
  fulfilledQty: number;
  remainingToFulfilQty: number;
  unitSellingPrice: number;
  discountAmount: number;
  taxRate: number;
  lineTotal: number;
}

export interface SalesOrderResponse {
  id: number;
  soNumber: string;
  customerId: number;
  customerCode: string;
  customerName: string;
  warehouseId: number;
  warehouseCode: string;
  warehouseName: string;
  orderDate: string;
  expectedDeliveryDate?: string;
  status: SalesOrderStatus;
  subtotal: number;
  discountAmount: number;
  taxAmount: number;
  totalAmount: number;
  notes?: string;
  cancellationReason?: string;
  createdByUserId?: number;
  createdByEmail: string;
  confirmedByUserId?: number;
  confirmedByEmail?: string;
  confirmedAt?: string;
  fulfilledByUserId?: number;
  fulfilledByEmail?: string;
  fulfilledAt?: string;
  items: SalesOrderItemResponse[];
  createdAt: string;
  updatedAt: string;
}

export interface SalesOrderHistoryResponse {
  id: number;
  salesOrderId: number;
  fromStatus?: SalesOrderStatus;
  toStatus: SalesOrderStatus;
  action: string;
  notes?: string;
  performedByUserId?: number;
  performedByEmail: string;
  createdAt: string;
}

export type TransferStatus =
  | 'DRAFT'
  | 'PENDING_APPROVAL'
  | 'APPROVED'
  | 'IN_TRANSIT'
  | 'PARTIALLY_RECEIVED'
  | 'RECEIVED'
  | 'REJECTED'
  | 'CANCELLED';

export interface TransferItemResponse {
  id: number;
  productId: number;
  productSku: string;
  productName: string;
  requestedQty: number;
  dispatchedQty: number;
  receivedQty: number;
  inTransitQty: number;
  remainingToDispatchQty: number;
}

export interface TransferResponse {
  id: number;
  transferNumber: string;
  sourceWarehouseId: number;
  sourceWarehouseCode: string;
  sourceWarehouseName: string;
  destinationWarehouseId: number;
  destinationWarehouseCode: string;
  destinationWarehouseName: string;
  status: TransferStatus;
  requestedByUserId?: number;
  requestedByEmail: string;
  approvedByUserId?: number;
  approvedByEmail?: string;
  dispatchedByUserId?: number;
  dispatchedByEmail?: string;
  receivedByUserId?: number;
  receivedByEmail?: string;
  transferDate: string;
  expectedArrivalDate?: string;
  dispatchDate?: string;
  receiptDate?: string;
  notes?: string;
  cancellationReason?: string;
  items: TransferItemResponse[];
  createdAt: string;
  updatedAt: string;
}

export interface TransferHistoryResponse {
  id: number;
  transferId: number;
  fromStatus?: TransferStatus;
  toStatus: TransferStatus;
  action: string;
  notes?: string;
  performedByUserId?: number;
  performedByEmail: string;
  createdAt: string;
}

export interface StatusCount {
  status: string;
  count: number;
}

export interface NamedValue {
  name: string;
  value: number;
}

export interface NamedQuantity {
  name: string;
  quantity: number;
}

export interface DailyRevenue {
  date: string;
  revenue: number;
}

export interface InventoryAnalytics {
  totalActiveProducts: number;
  totalActiveWarehouses: number;
  totalOnHandQty: number;
  totalReservedQty: number;
  totalAvailableQty: number;
  totalInventoryValuation: number;
  lowStockCount: number;
  outOfStockCount: number;
  distributionByWarehouse: NamedQuantity[];
  valuationByCategory: NamedValue[];
}

export interface SalesAnalytics {
  totalOrders: number;
  ordersByStatus: StatusCount[];
  recognizedRevenueFromFulfilledOrders: number;
  revenueOverTime: DailyRevenue[];
  topSellingProducts: NamedQuantity[];
  salesByWarehouse: NamedValue[];
  salesByCustomer: NamedValue[];
}

export interface ProcurementAnalytics {
  totalPurchaseOrders: number;
  ordersByStatus: StatusCount[];
  totalProcurementValue: number;
  purchaseValueBySupplier: NamedValue[];
  totalGoodsReceiptQty: number;
  pendingPurchaseOrderValue: number;
}

export interface TransferAnalytics {
  totalTransfers: number;
  transfersByStatus: StatusCount[];
  totalUnitsInTransit: number;
  transferActivityBySourceWarehouse: NamedQuantity[];
}

export interface DashboardAnalytics {
  inventory: InventoryAnalytics;
  sales: SalesAnalytics;
  procurement: ProcurementAnalytics;
  transfers: TransferAnalytics;
}

export type NotificationType =
  | 'LOW_STOCK'
  | 'OUT_OF_STOCK'
  | 'PURCHASE_ORDER_SUBMITTED'
  | 'PURCHASE_ORDER_APPROVED'
  | 'PURCHASE_ORDER_REJECTED'
  | 'GOODS_RECEIVED'
  | 'SALES_ORDER_CONFIRMED'
  | 'SALES_ORDER_FULFILLED'
  | 'SALES_ORDER_CANCELLED'
  | 'TRANSFER_DISPATCHED'
  | 'TRANSFER_RECEIVED';

export interface NotificationResponse {
  id: number;
  notificationType: NotificationType;
  title: string;
  message: string;
  relatedEntityType?: string;
  relatedEntityId?: string;
  read: boolean;
  createdAt: string;
  readAt?: string;
}

export interface UnreadCountResponse {
  unreadCount: number;
}
