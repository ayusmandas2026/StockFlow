import type { RoleName } from '../../types/api';

export function hasAnyRole(userRoles: RoleName[] | undefined, allowed: RoleName[]): boolean {
  if (!userRoles || userRoles.length === 0) {
    return false;
  }
  return allowed.some((role) => userRoles.includes(role));
}

export const PERMISSIONS = {
  catalogWrite: ['ADMIN', 'INVENTORY_MANAGER'] as RoleName[],
  warehouseWrite: ['ADMIN', 'INVENTORY_MANAGER'] as RoleName[],
  inventoryAdjust: ['ADMIN', 'INVENTORY_MANAGER'] as RoleName[],
  suppliersRead: ['ADMIN', 'PROCUREMENT_MANAGER', 'INVENTORY_MANAGER'] as RoleName[],
  suppliersWrite: ['ADMIN', 'PROCUREMENT_MANAGER'] as RoleName[],
  procurementRead: ['ADMIN', 'PROCUREMENT_MANAGER', 'INVENTORY_MANAGER'] as RoleName[],
  procurementWrite: ['ADMIN', 'PROCUREMENT_MANAGER'] as RoleName[],
  procurementApprove: ['ADMIN'] as RoleName[],
  salesRead: ['ADMIN', 'SALES_MANAGER', 'INVENTORY_MANAGER'] as RoleName[],
  salesWrite: ['ADMIN', 'SALES_MANAGER'] as RoleName[],
  transfersRead: ['ADMIN', 'INVENTORY_MANAGER', 'PROCUREMENT_MANAGER'] as RoleName[],
  transfersWrite: ['ADMIN', 'INVENTORY_MANAGER'] as RoleName[],
  analyticsDashboard: ['ADMIN'] as RoleName[],
  analyticsInventory: ['ADMIN', 'INVENTORY_MANAGER'] as RoleName[],
  analyticsSales: ['ADMIN', 'SALES_MANAGER'] as RoleName[],
  analyticsProcurement: ['ADMIN', 'PROCUREMENT_MANAGER'] as RoleName[],
  reportsGoodsReceipts: ['ADMIN', 'PROCUREMENT_MANAGER', 'INVENTORY_MANAGER'] as RoleName[],
  adminOnly: ['ADMIN'] as RoleName[],
};
