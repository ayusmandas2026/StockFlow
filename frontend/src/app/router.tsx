import { createBrowserRouter } from 'react-router-dom';
import { AppShell } from '../components/layout/AppShell';
import { ProtectedRoute } from '../components/layout/ProtectedRoute';
import { PERMISSIONS } from '../lib/constants/permissions';
import { LoginPage } from '../features/auth/LoginPage';
import { ForbiddenPage, NotFoundPage } from '../features/auth/StatusPages';
import { DashboardPage } from '../features/dashboard/DashboardPage';
import { ProductsPage } from '../features/catalog/ProductsPage';
import { CategoriesPage } from '../features/catalog/CategoriesPage';
import { WarehousesPage } from '../features/warehouses/WarehousesPage';
import { InventoryPage } from '../features/inventory/InventoryPage';
import { SuppliersPage } from '../features/suppliers/SuppliersPage';
import { PurchaseOrdersPage } from '../features/procurement/PurchaseOrdersPage';
import { CustomersPage } from '../features/customers/CustomersPage';
import { SalesOrdersPage } from '../features/sales/SalesOrdersPage';
import { TransfersPage } from '../features/transfers/TransfersPage';
import { AnalyticsPage } from '../features/analytics/AnalyticsPage';
import { ReportsPage } from '../features/reports/ReportsPage';
import { NotificationsPage } from '../features/notifications/NotificationsPage';
import { UsersPage } from '../features/users/UsersPage';

export const router = createBrowserRouter([
  {
    path: '/login',
    element: <LoginPage />,
  },
  {
    path: '/',
    element: (
      <ProtectedRoute>
        <AppShell />
      </ProtectedRoute>
    ),
    children: [
      { index: true, element: <DashboardPage /> },
      { path: 'products', element: <ProductsPage /> },
      { path: 'categories', element: <CategoriesPage /> },
      { path: 'warehouses', element: <WarehousesPage /> },
      { path: 'inventory', element: <InventoryPage /> },
      {
        path: 'suppliers',
        element: (
          <ProtectedRoute allowedRoles={PERMISSIONS.suppliersRead}>
            <SuppliersPage />
          </ProtectedRoute>
        ),
      },
      {
        path: 'purchase-orders',
        element: (
          <ProtectedRoute allowedRoles={PERMISSIONS.procurementRead}>
            <PurchaseOrdersPage />
          </ProtectedRoute>
        ),
      },
      {
        path: 'customers',
        element: (
          <ProtectedRoute allowedRoles={PERMISSIONS.salesRead}>
            <CustomersPage />
          </ProtectedRoute>
        ),
      },
      {
        path: 'sales-orders',
        element: (
          <ProtectedRoute allowedRoles={PERMISSIONS.salesRead}>
            <SalesOrdersPage />
          </ProtectedRoute>
        ),
      },
      {
        path: 'transfers',
        element: (
          <ProtectedRoute allowedRoles={PERMISSIONS.transfersRead}>
            <TransfersPage />
          </ProtectedRoute>
        ),
      },
      { path: 'analytics', element: <AnalyticsPage /> },
      { path: 'reports', element: <ReportsPage /> },
      { path: 'notifications', element: <NotificationsPage /> },
      {
        path: 'users',
        element: (
          <ProtectedRoute allowedRoles={PERMISSIONS.adminOnly}>
            <UsersPage />
          </ProtectedRoute>
        ),
      },
      { path: 'forbidden', element: <ForbiddenPage /> },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
]);
