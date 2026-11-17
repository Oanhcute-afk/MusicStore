import { adminAlertCount } from './adminSidebarState.mjs';
import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { BarChart3, Package, ShoppingBag, Warehouse, TicketPercent, FileText, Settings, ChevronDown } from 'lucide-react';
import './admin-sidebar-groups.css';
const groups = [
  {
    id: 'analytics',
    label: 'Tổng quan & phân tích',
    icon: BarChart3,
    items: [['overview', 'Dashboard'], ['reports', 'Báo cáo'], ['trends', 'Xu hướng'], ['support-ratings', 'Chất lượng hỗ trợ']]
  },
  {
    id: 'catalog',
    label: 'Quản lý sản phẩm',
    icon: Package,
    items: [
      ['products', 'Sản phẩm'],
      ['catalog-quality', 'Chất lượng Catalog'],
      ['editorials', 'Nội dung nhạc cụ'],
      ['variants', 'Biến thể'],
      ['categories', 'Danh mục'],
      ['brands', 'Thương hiệu'],
      ['images', 'Ảnh'],
      ['attributes', 'Thuộc tính'],
      ['category-brands', 'Gán thương hiệu'],
      ['attribute-values', 'Giá trị thuộc tính']
    ]
  },
  {
    id: 'orders',
    label: 'Đơn hàng & giao hàng',
    icon: ShoppingBag,
    items: [
      ['orders', 'Đơn hàng'],
      ['shipments', 'Giao hàng'],
      ['shipping-rates', 'Phí vận chuyển'],
      ['cases', 'Khiếu nại & bảo hành']
    ]
  },
  {
    id: 'inventory',
    label: 'Quản lý kho',
    icon: Warehouse,
    items: [['stock', 'Nhập kho'], ['inventory', 'Kho & lịch sử'], ['reorder', 'Dự báo nhập kho']]
  },
  {
    id: 'marketing',
    label: 'Ưu đãi & thành viên',
    icon: TicketPercent,
    items: [['promotions', 'Khuyến mãi'], ['coupons', 'Coupon'], ['loyalty', 'Khách hàng thân thiết']]
  },
  {
    id: 'content',
    label: 'Bài viết & tương tác',
    icon: FileText,
    items: [
      ['article-categories', 'Danh mục bài viết'],
      ['articles', 'Bài viết'],
      ['reviews', 'Đánh giá'],
      ['comments-replies', 'Bình luận']
    ]
  },
  {
    id: 'system',
    label: 'Quản trị hệ thống',
    icon: Settings,
    items: [['users', 'Tài khoản'], ['audit', 'Nhật ký hoạt động'], ['ai-monitor', 'Quản lý AI']]
  }
];
export const adminTabs = groups.flatMap(g => g.items);
export default function AdminSidebar({
  tab,
  onTab,
  alerts
}) {
  const activeGroup = groups.find(g => g.items.some(([key]) => key === tab))?.id;
  const [expanded, setExpanded] = useState(activeGroup || 'analytics');
  // Dashboard shortcuts can navigate directly to any module.
  useEffect(() => {
    if (activeGroup) setExpanded(activeGroup);
  }, [activeGroup, tab]);
  const count = key => adminAlertCount(key, alerts);
  return <aside className="admin-sidebar ms-grouped-sidebar">
    <h2>MusicStore <small>ADMIN</small></h2>
    <nav className="ms-admin-groups" aria-label="Điều hướng quản trị">
      {groups.map(({
        id,
        label,
        icon: Icon,
        items
      }) => {
        const open = expanded === id,
          active = activeGroup === id;
        const total = items.reduce((n, [key]) => n + count(key), 0);
        return <div className="ms-admin-group" key={id}>
          <button
            type="button"
            className={'ms-admin-group-toggle' + (active ? ' group-active' : '')}
            aria-expanded={open}
            aria-controls={`admin-group-${id}`}
            onClick={() => setExpanded(prev => prev === id ? null : id)}
          >
            <Icon size={17} aria-hidden="true" />
            <span className="ms-admin-group-label">
              {label}
            </span>
            {!open && total > 0 && <span className="ms-admin-count" aria-label={`${total} công việc cần chú ý`}>
              {total}
            </span>}
            <ChevronDown
              size={15}
              aria-hidden="true"
              className={open ? 'ms-group-chevron open' : 'ms-group-chevron'}
            />
          </button>
          <div id={`admin-group-${id}`} className="ms-admin-group-items" hidden={!open}>
            {items.map(([key, name]) => <button
              type="button"
              key={key}
              className={'ms-admin-child' + (tab === key ? ' active' : '')}
              aria-current={tab === key ? 'page' : undefined}
              onClick={() => onTab(key)}
            >
              <span>
                {name}
              </span>
              {count(key) > 0 && <span className="ms-admin-count">
                {count(key)}
              </span>}
            </button>)}
          </div>
        </div>;
      })}
    </nav>
    <Link to="/">← Trở về website</Link>
  </aside>;
}
