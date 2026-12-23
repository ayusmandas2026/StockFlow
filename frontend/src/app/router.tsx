import { lazy, Suspense, type ReactNode } from 'react';
import { createBrowserRouter } from 'react-router-dom';
import { AppShell } from '../components/layout/AppShell';
import { ProtectedRoute } from '../components/layout/ProtectedRoute';
import { LoadingState } from '../components/feedback/Feedback';
import { PERMISSIONS } from '../lib/constants/permissions';
import { LoginPage } from '../features/auth/LoginPage';
import { ForbiddenPage, NotFoundPage } from '../features/auth/StatusPages';

const DashboardPage = lazy(() =>
  import('../features/dashboard/DashboardPage').then((m) => ({ default: m.DashboardPage })),
);
const ProductsPage = lazy(() =>
  import('../features/catalog/ProductsPage').then((m) => ({ default: m.ProductsPage })),
);
const CategoriesPage = lazy(() =>
  import('../features/catalog/CategoriesPage').then((m) => ({ default: m.CategoriesPage })),
);
const WarehousesPage = lazy(() =>
  import('../features/warehouses/WarehousesPage').then((m) => ({ default: m.WarehousesPage })),
);
const InventoryPage = lazy(() =>
  import('../features/inventory/InventoryPage').then((m) => ({ default: m.InventoryPage })),
);
const SuppliersPage = lazy(() =>
  import('../features/suppliers/SuppliersPage').then((m) => ({ default: m.SuppliersPage })),
);
const PurchaseOrdersPage = lazy(() =>
  import('../features/procurement/PurchaseOrdersPage').then((m) => ({
    default: m.PurchaseOrdersPage,
  })),
);
const CustomersPage = lazy(() =>
  import('../features/customers/CustomersPage').then((m) => ({ default: m.CustomersPage })),
);
const SalesOrdersPage = lazy(() =>
  import('../features/sales/SalesOrdersPage').then((m) => ({ default: m.SalesOrdersPage })),
);
const TransfersPage = lazy(() =>
  import('../features/transfers/TransfersPage').then((m) => ({ default: m.TransfersPage })),
);
const AnalyticsPage = lazy(() =>
  import('../features/analytics/AnalyticsPage').then((m) => ({ default: m.AnalyticsPage })),
);
const ReportsPage = lazy(() =>
  import('../features/reports/ReportsPage').then((m) => ({ default: m.ReportsPage })),
);
const NotificationsPage = lazy(() =>
  import('../features/notifications/NotificationsPage').then((m) => ({
    default: m.NotificationsPage,
  })),
);
const UsersPage = lazy(() =>
  import('../features/users/UsersPage').then((m) => ({ default: m.UsersPage })),
);

function withSuspense(node: ReactNode) {
  return <Suspense fallback={<LoadingState message="Loading page..." />}>{node}</Suspense>;
}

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
      { index: true, element: withSuspense(<DashboardPage />) },
      { path: 'products', element: withSuspense(<ProductsPage />) },
      { path: 'categories', element: withSuspense(<CategoriesPage />) },
      { path: 'warehouses', element: withSuspense(<WarehousesPage />) },
      { path: 'inventory', element: withSuspense(<InventoryPage />) },
      {
        path: 'suppliers',
        element: (
          <ProtectedRoute allowedRoles={PERMISSIONS.suppliersRead}>
            {withSuspense(<SuppliersPage />)}
          </ProtectedRoute>
        ),
      },
      {
        path: 'purchase-orders',
        element: (
          <ProtectedRoute allowedRoles={PERMISSIONS.procurementRead}>
            {withSuspense(<PurchaseOrdersPage />)}
          </ProtectedRoute>
        ),
      },
      {
        path: 'customers',
        element: (
          <ProtectedRoute allowedRoles={PERMISSIONS.salesRead}>
            {withSuspense(<CustomersPage />)}
          </ProtectedRoute>
        ),
      },
      {
        path: 'sales-orders',
        element: (
          <ProtectedRoute allowedRoles={PERMISSIONS.salesRead}>
            {withSuspense(<SalesOrdersPage />)}
          </ProtectedRoute>
        ),
      },
      {
        path: 'transfers',
        element: (
          <ProtectedRoute allowedRoles={PERMISSIONS.transfersRead}>
            {withSuspense(<TransfersPage />)}
          </ProtectedRoute>
        ),
      },
      { path: 'analytics', element: withSuspense(<AnalyticsPage />) },
      { path: 'reports', element: withSuspense(<ReportsPage />) },
      { path: 'notifications', element: withSuspense(<NotificationsPage />) },
      {
        path: 'users',
        element: (
          <ProtectedRoute allowedRoles={PERMISSIONS.adminOnly}>
            {withSuspense(<UsersPage />)}
          </ProtectedRoute>
        ),
      },
      { path: 'forbidden', element: <ForbiddenPage /> },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
]);
