import { apiClient } from './client';
import type {
  ApiResponse,
  AuthTokenResponse,
  CategoryResponse,
  CustomerResponse,
  CustomerType,
  DashboardAnalytics,
  GoodsReceiptResponse,
  InventoryAnalytics,
  InventoryBalanceResponse,
  MovementType,
  NotificationResponse,
  NotificationType,
  PageResponse,
  ProcurementAnalytics,
  ProductResponse,
  PurchaseOrderResponse,
  PurchaseOrderStatus,
  RoleName,
  SalesAnalytics,
  SalesOrderHistoryResponse,
  SalesOrderResponse,
  SalesOrderStatus,
  StockMovementResponse,
  StockReservationResponse,
  StockReservationStatus,
  SupplierProductResponse,
  SupplierResponse,
  TransferAnalytics,
  TransferHistoryResponse,
  TransferResponse,
  TransferStatus,
  UnreadCountResponse,
  UserResponse,
  WarehouseResponse,
} from '../../types/api';

function compact<T extends Record<string, unknown>>(params?: T): Record<string, unknown> {
  if (!params) {
    return {};
  }
  const result: Record<string, unknown> = {};
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== null && value !== '') {
      result[key] = value;
    }
  }
  return result;
}

export const authApi = {
  async login(email: string, password: string): Promise<AuthTokenResponse> {
    const res = await apiClient.post<ApiResponse<AuthTokenResponse>>('/auth/login', {
      email,
      password,
    });
    return res.data.data;
  },
  async logout(): Promise<void> {
    await apiClient.post('/auth/logout');
  },
  async me(): Promise<UserResponse> {
    const res = await apiClient.get<ApiResponse<UserResponse>>('/auth/me');
    return res.data.data;
  },
};

export const userApi = {
  async list(page = 0, size = 20): Promise<PageResponse<UserResponse>> {
    const res = await apiClient.get<ApiResponse<PageResponse<UserResponse>>>('/users', {
      params: { page, size },
    });
    return res.data.data;
  },
  async get(id: number): Promise<UserResponse> {
    const res = await apiClient.get<ApiResponse<UserResponse>>(`/users/${id}`);
    return res.data.data;
  },
  async create(payload: {
    fullName: string;
    email: string;
    password: string;
    roles: RoleName[];
    enabled: boolean;
  }): Promise<UserResponse> {
    const res = await apiClient.post<ApiResponse<UserResponse>>('/users', payload);
    return res.data.data;
  },
  async updateStatus(id: number, enabled: boolean): Promise<UserResponse> {
    const res = await apiClient.patch<ApiResponse<UserResponse>>(`/users/${id}/status`, {
      enabled,
    });
    return res.data.data;
  },
  async updateRoles(id: number, roles: RoleName[]): Promise<UserResponse> {
    const res = await apiClient.put<ApiResponse<UserResponse>>(`/users/${id}/roles`, { roles });
    return res.data.data;
  },
};

export const categoryApi = {
  async list(params?: { active?: boolean; page?: number; size?: number }): Promise<PageResponse<CategoryResponse>> {
    const res = await apiClient.get<ApiResponse<PageResponse<CategoryResponse>>>('/categories', {
      params: compact(params),
    });
    return res.data.data;
  },
  async create(payload: { name: string; description?: string; active?: boolean }): Promise<CategoryResponse> {
    const res = await apiClient.post<ApiResponse<CategoryResponse>>('/categories', payload);
    return res.data.data;
  },
  async update(id: number, payload: { name: string; description?: string; active?: boolean }): Promise<CategoryResponse> {
    const res = await apiClient.put<ApiResponse<CategoryResponse>>(`/categories/${id}`, payload);
    return res.data.data;
  },
  async updateStatus(id: number, active: boolean): Promise<CategoryResponse> {
    const res = await apiClient.patch<ApiResponse<CategoryResponse>>(`/categories/${id}/status`, {
      active,
    });
    return res.data.data;
  },
};

export const productApi = {
  async list(params?: {
    search?: string;
    categoryId?: number;
    active?: boolean;
    page?: number;
    size?: number;
  }): Promise<PageResponse<ProductResponse>> {
    const res = await apiClient.get<ApiResponse<PageResponse<ProductResponse>>>('/products', {
      params: compact(params),
    });
    return res.data.data;
  },
  async get(id: number): Promise<ProductResponse> {
    const res = await apiClient.get<ApiResponse<ProductResponse>>(`/products/${id}`);
    return res.data.data;
  },
  async create(payload: {
    sku: string;
    name: string;
    description?: string;
    categoryId: number;
    unitOfMeasure: string;
    costPrice: number;
    sellingPrice: number;
    reorderLevel: number;
    active?: boolean;
  }): Promise<ProductResponse> {
    const res = await apiClient.post<ApiResponse<ProductResponse>>('/products', payload);
    return res.data.data;
  },
  async update(
    id: number,
    payload: {
      sku: string;
      name: string;
      description?: string;
      categoryId: number;
      unitOfMeasure: string;
      costPrice: number;
      sellingPrice: number;
      reorderLevel: number;
      active?: boolean;
    },
  ): Promise<ProductResponse> {
    const res = await apiClient.put<ApiResponse<ProductResponse>>(`/products/${id}`, payload);
    return res.data.data;
  },
  async updateStatus(id: number, active: boolean): Promise<ProductResponse> {
    const res = await apiClient.patch<ApiResponse<ProductResponse>>(`/products/${id}/status`, {
      active,
    });
    return res.data.data;
  },
};

export const warehouseApi = {
  async list(params?: { active?: boolean; page?: number; size?: number }): Promise<PageResponse<WarehouseResponse>> {
    const res = await apiClient.get<ApiResponse<PageResponse<WarehouseResponse>>>('/warehouses', {
      params: compact(params),
    });
    return res.data.data;
  },
  async get(id: number): Promise<WarehouseResponse> {
    const res = await apiClient.get<ApiResponse<WarehouseResponse>>(`/warehouses/${id}`);
    return res.data.data;
  },
  async create(payload: {
    code: string;
    name: string;
    address?: string;
    city?: string;
    state?: string;
    postalCode?: string;
    active?: boolean;
  }): Promise<WarehouseResponse> {
    const res = await apiClient.post<ApiResponse<WarehouseResponse>>('/warehouses', payload);
    return res.data.data;
  },
  async update(
    id: number,
    payload: {
      code: string;
      name: string;
      address?: string;
      city?: string;
      state?: string;
      postalCode?: string;
      active?: boolean;
    },
  ): Promise<WarehouseResponse> {
    const res = await apiClient.put<ApiResponse<WarehouseResponse>>(`/warehouses/${id}`, payload);
    return res.data.data;
  },
  async updateStatus(id: number, active: boolean): Promise<WarehouseResponse> {
    const res = await apiClient.patch<ApiResponse<WarehouseResponse>>(`/warehouses/${id}/status`, {
      active,
    });
    return res.data.data;
  },
};

export const inventoryApi = {
  async list(params?: {
    productId?: number;
    warehouseId?: number;
    page?: number;
    size?: number;
  }): Promise<PageResponse<InventoryBalanceResponse>> {
    const res = await apiClient.get<ApiResponse<PageResponse<InventoryBalanceResponse>>>('/inventory', {
      params: compact(params),
    });
    return res.data.data;
  },
  async lowStock(params?: {
    warehouseId?: number;
    categoryId?: number;
    activeOnly?: boolean;
    page?: number;
    size?: number;
  }): Promise<PageResponse<InventoryBalanceResponse>> {
    const res = await apiClient.get<ApiResponse<PageResponse<InventoryBalanceResponse>>>(
      '/inventory/low-stock',
      { params: compact(params) },
    );
    return res.data.data;
  },
  async adjust(payload: {
    productId: number;
    warehouseId: number;
    movementType: 'INITIAL_STOCK' | 'ADJUSTMENT_IN' | 'ADJUSTMENT_OUT';
    quantity: number;
    reason: string;
    referenceNumber?: string;
    idempotencyKey?: string;
  }): Promise<StockMovementResponse> {
    const res = await apiClient.post<ApiResponse<StockMovementResponse>>(
      '/inventory/adjustments',
      payload,
    );
    return res.data.data;
  },
  async movements(params?: {
    productId?: number;
    warehouseId?: number;
    movementType?: MovementType;
    page?: number;
    size?: number;
  }): Promise<PageResponse<StockMovementResponse>> {
    const res = await apiClient.get<ApiResponse<PageResponse<StockMovementResponse>>>(
      '/inventory/movements',
      { params: compact(params) },
    );
    return res.data.data;
  },
  async reservations(params?: {
    salesOrderId?: number;
    productId?: number;
    warehouseId?: number;
    status?: StockReservationStatus;
    page?: number;
    size?: number;
  }): Promise<PageResponse<StockReservationResponse>> {
    const res = await apiClient.get<ApiResponse<PageResponse<StockReservationResponse>>>(
      '/inventory/reservations',
      { params: compact(params) },
    );
    return res.data.data;
  },
};

export const supplierApi = {
  async list(params?: {
    search?: string;
    active?: boolean;
    page?: number;
    size?: number;
  }): Promise<PageResponse<SupplierResponse>> {
    const res = await apiClient.get<ApiResponse<PageResponse<SupplierResponse>>>('/suppliers', {
      params: compact(params),
    });
    return res.data.data;
  },
  async get(id: number): Promise<SupplierResponse> {
    const res = await apiClient.get<ApiResponse<SupplierResponse>>(`/suppliers/${id}`);
    return res.data.data;
  },
  async create(payload: {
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
    active?: boolean;
  }): Promise<SupplierResponse> {
    const res = await apiClient.post<ApiResponse<SupplierResponse>>('/suppliers', payload);
    return res.data.data;
  },
  async update(
    id: number,
    payload: {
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
      active?: boolean;
    },
  ): Promise<SupplierResponse> {
    const res = await apiClient.put<ApiResponse<SupplierResponse>>(`/suppliers/${id}`, payload);
    return res.data.data;
  },
  async updateStatus(id: number, active: boolean): Promise<SupplierResponse> {
    const res = await apiClient.patch<ApiResponse<SupplierResponse>>(`/suppliers/${id}/status`, {
      active,
    });
    return res.data.data;
  },
  async listProducts(supplierId: number): Promise<SupplierProductResponse[]> {
    const res = await apiClient.get<ApiResponse<SupplierProductResponse[]>>(
      `/suppliers/${supplierId}/products`,
    );
    return res.data.data;
  },
  async addProduct(
    supplierId: number,
    payload: {
      productId: number;
      supplierProductCode?: string;
      unitPurchasePrice: number;
      minOrderQty: number;
      leadTimeDays: number;
      active?: boolean;
    },
  ): Promise<SupplierProductResponse> {
    const res = await apiClient.post<ApiResponse<SupplierProductResponse>>(
      `/suppliers/${supplierId}/products`,
      payload,
    );
    return res.data.data;
  },
};

export const purchaseOrderApi = {
  async list(params?: {
    supplierId?: number;
    warehouseId?: number;
    status?: PurchaseOrderStatus;
    fromDate?: string;
    toDate?: string;
    page?: number;
    size?: number;
  }): Promise<PageResponse<PurchaseOrderResponse>> {
    const res = await apiClient.get<ApiResponse<PageResponse<PurchaseOrderResponse>>>(
      '/purchase-orders',
      { params: compact(params) },
    );
    return res.data.data;
  },
  async get(id: number): Promise<PurchaseOrderResponse> {
    const res = await apiClient.get<ApiResponse<PurchaseOrderResponse>>(`/purchase-orders/${id}`);
    return res.data.data;
  },
  async create(payload: {
    poNumber: string;
    supplierId: number;
    warehouseId: number;
    orderDate: string;
    expectedDeliveryDate?: string;
    notes?: string;
    items: Array<{ productId: number; orderedQty: number; unitPrice: number; taxRate?: number }>;
  }): Promise<PurchaseOrderResponse> {
    const res = await apiClient.post<ApiResponse<PurchaseOrderResponse>>('/purchase-orders', payload);
    return res.data.data;
  },
  async submit(id: number): Promise<PurchaseOrderResponse> {
    const res = await apiClient.post<ApiResponse<PurchaseOrderResponse>>(
      `/purchase-orders/${id}/submit`,
    );
    return res.data.data;
  },
  async approve(id: number): Promise<PurchaseOrderResponse> {
    const res = await apiClient.post<ApiResponse<PurchaseOrderResponse>>(
      `/purchase-orders/${id}/approve`,
    );
    return res.data.data;
  },
  async reject(id: number, reason: string): Promise<PurchaseOrderResponse> {
    const res = await apiClient.post<ApiResponse<PurchaseOrderResponse>>(
      `/purchase-orders/${id}/reject`,
      { reason },
    );
    return res.data.data;
  },
  async cancel(id: number, reason?: string): Promise<PurchaseOrderResponse> {
    const res = await apiClient.post<ApiResponse<PurchaseOrderResponse>>(
      `/purchase-orders/${id}/cancel`,
      reason ? { reason } : {},
    );
    return res.data.data;
  },
  async listReceipts(id: number): Promise<GoodsReceiptResponse[]> {
    const res = await apiClient.get<ApiResponse<GoodsReceiptResponse[]>>(
      `/purchase-orders/${id}/receipts`,
    );
    return res.data.data;
  },
};

export const goodsReceiptApi = {
  async create(payload: {
    receiptNumber: string;
    purchaseOrderId: number;
    receivedDate: string;
    supplierDeliveryReference?: string;
    idempotencyKey?: string;
    notes?: string;
    items: Array<{ productId: number; receivedQty: number }>;
  }): Promise<GoodsReceiptResponse> {
    const res = await apiClient.post<ApiResponse<GoodsReceiptResponse>>('/goods-receipts', payload);
    return res.data.data;
  },
};

export const customerApi = {
  async list(params?: {
    search?: string;
    customerType?: CustomerType;
    active?: boolean;
    page?: number;
    size?: number;
  }): Promise<PageResponse<CustomerResponse>> {
    const res = await apiClient.get<ApiResponse<PageResponse<CustomerResponse>>>('/customers', {
      params: compact(params),
    });
    return res.data.data;
  },
  async create(payload: {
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
    active?: boolean;
  }): Promise<CustomerResponse> {
    const res = await apiClient.post<ApiResponse<CustomerResponse>>('/customers', payload);
    return res.data.data;
  },
  async update(
    id: number,
    payload: {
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
      active?: boolean;
    },
  ): Promise<CustomerResponse> {
    const res = await apiClient.put<ApiResponse<CustomerResponse>>(`/customers/${id}`, payload);
    return res.data.data;
  },
  async updateStatus(id: number, active: boolean): Promise<CustomerResponse> {
    const res = await apiClient.patch<ApiResponse<CustomerResponse>>(`/customers/${id}/status`, {
      active,
    });
    return res.data.data;
  },
};

export const salesOrderApi = {
  async list(params?: {
    customerId?: number;
    warehouseId?: number;
    status?: SalesOrderStatus;
    fromDate?: string;
    toDate?: string;
    page?: number;
    size?: number;
  }): Promise<PageResponse<SalesOrderResponse>> {
    const res = await apiClient.get<ApiResponse<PageResponse<SalesOrderResponse>>>('/sales-orders', {
      params: compact(params),
    });
    return res.data.data;
  },
  async get(id: number): Promise<SalesOrderResponse> {
    const res = await apiClient.get<ApiResponse<SalesOrderResponse>>(`/sales-orders/${id}`);
    return res.data.data;
  },
  async history(id: number): Promise<SalesOrderHistoryResponse[]> {
    const res = await apiClient.get<ApiResponse<SalesOrderHistoryResponse[]>>(
      `/sales-orders/${id}/history`,
    );
    return res.data.data;
  },
  async create(payload: {
    soNumber: string;
    customerId: number;
    warehouseId: number;
    orderDate: string;
    expectedDeliveryDate?: string;
    notes?: string;
    items: Array<{
      productId: number;
      orderedQty: number;
      unitSellingPrice: number;
      discountAmount?: number;
      taxRate?: number;
    }>;
  }): Promise<SalesOrderResponse> {
    const res = await apiClient.post<ApiResponse<SalesOrderResponse>>('/sales-orders', payload);
    return res.data.data;
  },
  async submit(id: number): Promise<SalesOrderResponse> {
    const res = await apiClient.post<ApiResponse<SalesOrderResponse>>(`/sales-orders/${id}/submit`);
    return res.data.data;
  },
  async confirm(id: number): Promise<SalesOrderResponse> {
    const res = await apiClient.post<ApiResponse<SalesOrderResponse>>(`/sales-orders/${id}/confirm`);
    return res.data.data;
  },
  async fulfil(
    id: number,
    payload: {
      fulfilmentDate: string;
      idempotencyKey?: string;
      notes?: string;
      items: Array<{ productId: number; quantity: number }>;
    },
  ): Promise<SalesOrderResponse> {
    const res = await apiClient.post<ApiResponse<SalesOrderResponse>>(
      `/sales-orders/${id}/fulfil`,
      payload,
    );
    return res.data.data;
  },
  async cancel(id: number, reason?: string): Promise<SalesOrderResponse> {
    const res = await apiClient.post<ApiResponse<SalesOrderResponse>>(
      `/sales-orders/${id}/cancel`,
      reason ? { reason } : {},
    );
    return res.data.data;
  },
};

export const transferApi = {
  async list(params?: {
    sourceWarehouseId?: number;
    destinationWarehouseId?: number;
    status?: TransferStatus;
    fromDate?: string;
    toDate?: string;
    page?: number;
    size?: number;
  }): Promise<PageResponse<TransferResponse>> {
    const res = await apiClient.get<ApiResponse<PageResponse<TransferResponse>>>('/transfers', {
      params: compact(params),
    });
    return res.data.data;
  },
  async get(id: number): Promise<TransferResponse> {
    const res = await apiClient.get<ApiResponse<TransferResponse>>(`/transfers/${id}`);
    return res.data.data;
  },
  async history(id: number): Promise<TransferHistoryResponse[]> {
    const res = await apiClient.get<ApiResponse<TransferHistoryResponse[]>>(
      `/transfers/${id}/history`,
    );
    return res.data.data;
  },
  async create(payload: {
    transferNumber: string;
    sourceWarehouseId: number;
    destinationWarehouseId: number;
    transferDate: string;
    expectedArrivalDate?: string;
    notes?: string;
    items: Array<{ productId: number; requestedQty: number }>;
  }): Promise<TransferResponse> {
    const res = await apiClient.post<ApiResponse<TransferResponse>>('/transfers', payload);
    return res.data.data;
  },
  async submit(id: number): Promise<TransferResponse> {
    const res = await apiClient.post<ApiResponse<TransferResponse>>(`/transfers/${id}/submit`);
    return res.data.data;
  },
  async approve(id: number): Promise<TransferResponse> {
    const res = await apiClient.post<ApiResponse<TransferResponse>>(`/transfers/${id}/approve`);
    return res.data.data;
  },
  async dispatch(
    id: number,
    payload: { actionDate: string; notes?: string; items?: Array<{ productId: number; quantity: number }> },
  ): Promise<TransferResponse> {
    const res = await apiClient.post<ApiResponse<TransferResponse>>(
      `/transfers/${id}/dispatch`,
      payload,
    );
    return res.data.data;
  },
  async receive(
    id: number,
    payload: { actionDate: string; notes?: string; items?: Array<{ productId: number; quantity: number }> },
  ): Promise<TransferResponse> {
    const res = await apiClient.post<ApiResponse<TransferResponse>>(
      `/transfers/${id}/receive`,
      payload,
    );
    return res.data.data;
  },
  async cancel(id: number, reason?: string): Promise<TransferResponse> {
    const res = await apiClient.post<ApiResponse<TransferResponse>>(
      `/transfers/${id}/cancel`,
      reason ? { reason } : {},
    );
    return res.data.data;
  },
};

export const analyticsApi = {
  async dashboard(params?: { fromDate?: string; toDate?: string }): Promise<DashboardAnalytics> {
    const res = await apiClient.get<ApiResponse<DashboardAnalytics>>('/analytics/dashboard', {
      params: compact(params),
    });
    return res.data.data;
  },
  async inventory(): Promise<InventoryAnalytics> {
    const res = await apiClient.get<ApiResponse<InventoryAnalytics>>('/analytics/inventory');
    return res.data.data;
  },
  async sales(params?: { fromDate?: string; toDate?: string }): Promise<SalesAnalytics> {
    const res = await apiClient.get<ApiResponse<SalesAnalytics>>('/analytics/sales', {
      params: compact(params),
    });
    return res.data.data;
  },
  async procurement(params?: { fromDate?: string; toDate?: string }): Promise<ProcurementAnalytics> {
    const res = await apiClient.get<ApiResponse<ProcurementAnalytics>>('/analytics/procurement', {
      params: compact(params),
    });
    return res.data.data;
  },
  async transfers(params?: { fromDate?: string; toDate?: string }): Promise<TransferAnalytics> {
    const res = await apiClient.get<ApiResponse<TransferAnalytics>>('/analytics/transfers', {
      params: compact(params),
    });
    return res.data.data;
  },
};

export const notificationApi = {
  async list(params?: {
    type?: NotificationType;
    page?: number;
    size?: number;
  }): Promise<PageResponse<NotificationResponse>> {
    const res = await apiClient.get<ApiResponse<PageResponse<NotificationResponse>>>(
      '/notifications',
      { params: compact(params) },
    );
    return res.data.data;
  },
  async listUnread(params?: {
    type?: NotificationType;
    page?: number;
    size?: number;
  }): Promise<PageResponse<NotificationResponse>> {
    const res = await apiClient.get<ApiResponse<PageResponse<NotificationResponse>>>(
      '/notifications/unread',
      { params: compact(params) },
    );
    return res.data.data;
  },
  async unreadCount(): Promise<UnreadCountResponse> {
    const res = await apiClient.get<ApiResponse<UnreadCountResponse>>(
      '/notifications/unread-count',
    );
    return res.data.data;
  },
  async markRead(id: number): Promise<NotificationResponse> {
    const res = await apiClient.patch<ApiResponse<NotificationResponse>>(
      `/notifications/${id}/read`,
    );
    return res.data.data;
  },
  async markAllRead(): Promise<{ updated: number }> {
    const res = await apiClient.post<ApiResponse<{ updated: number }>>('/notifications/read-all');
    return res.data.data;
  },
};
