import { ClipboardList, ChevronDown } from 'lucide-react';
import { auditView } from '../auditFormat.mjs';
import { dateText } from '../api';
import './audit-vi.css';
export default function AuditRows({
  rows
}) {
  return <div className="ms-audit-list">
    {rows.map(row => {
      const view = auditView(row);
      return <article className="ms-audit-entry" key={row.id}>
        <div className="ms-audit-icon">
          <ClipboardList size={18} />
        </div>
        <div className="ms-audit-main">
          <strong className="ms-audit-title">
            {view.title}
          </strong>
          <div className="ms-audit-meta">{row.actor_name} · {view.role} · {dateText(row.created_at)}</div>
          <div className="ms-audit-target">
            {view.target}
          </div>
          {view.reason && <p className="ms-audit-reason"><b>Lý do / ghi chú:</b> {view.reason}</p>}
          {view.changes.length > 0 ? <details className="ms-audit-details">
            <summary>Thay đổi trước / sau <ChevronDown size={15} /></summary>
            <div className="table-scroll">
              <table>
                <thead>
                  <tr>
                    <th>Thông tin</th>
                    <th>Trước</th>
                    <th>Sau</th>
                  </tr>
                </thead>
                <tbody>
                  {view.changes.map((c, i) => <tr key={i}>
                    <td>
                      {c.label}
                    </td>
                    <td>
                      {c.before}
                    </td>
                    <td>
                      {c.after}
                    </td>
                  </tr>)}
                </tbody>
              </table>
            </div>
          </details> : <small className="ms-audit-meta">Không có dữ liệu thay đổi chi tiết được lưu.</small>}
        </div>
      </article>;
    })}
  </div>;
}
