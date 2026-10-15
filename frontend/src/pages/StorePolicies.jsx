import { Link, useParams } from 'react-router-dom';
import { Guitar, ArrowRight } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
export const policies = {
  'gioi-thieu': [
    'Giới thiệu cửa hàng',
    'MusicStore là không gian giới thiệu và khám phá nhạc cụ dành cho người mới học, người chơi lâu năm và người yêu âm nhạc.',
    'Chúng tôi xây dựng catalog với giá, thông số kỹ thuật, âm thanh minh họa và các công cụ so sánh để hỗ trợ lựa chọn. Trợ lý AI giúp tham khảo sản phẩm theo nhu cầu và ngân sách.',
    'Đây là website phiên bản thử nghiệm; giao dịch online và hoàn tiền hiện được mô phỏng, không phát sinh chuyển tiền thật.'
  ],
  'lien-he': [
    'Liên hệ',
    'Bạn có thể gửi câu hỏi về sản phẩm ở trang chi tiết hoặc đăng nhập để trò chuyện với nhân viên qua chức năng Hỗ trợ.',
    'Với vấn đề đơn hàng, hãy sử dụng mục Đơn đã mua để gửi yêu cầu có mã đơn tương ứng. Website chưa công bố hotline hoặc địa chỉ cửa hàng giao dịch thực tế.'
  ],
  'van-chuyen': [
    'Chính sách vận chuyển',
    'Phí giao hàng được hiển thị tại bước thanh toán. Đơn hàng từ 2 triệu đồng được miễn phí giao theo cấu hình hiện tại; đơn thấp hơn có phí 30.000đ.',
    'Theo dõi trạng thái trong Đơn đã mua. Khi giao không thành công, nhân viên ghi nhận lý do và có thể sắp xếp giao lại. Không cam kết thời gian giao khi chưa xác minh địa chỉ.'
  ],
  'doi-tra': [
    'Chính sách đổi trả',
    'Khách có thể gửi khiếu nại trong 7 ngày kể từ lúc hệ thống ghi nhận đã giao, trước khi xác nhận nhận đủ hàng. Yêu cầu đang xử lý tạm dừng tự chốt đơn.',
    'Nhân viên tiếp nhận, kiểm tra; trưởng nhóm quyết định đổi cùng SKU theo số lượng yêu cầu, hoàn tiền theo sản phẩm hoặc từ chối có lý do. Chỉ ghi nhận hoàn tất sau khi phương án đã được xử lý.',
    'Việc hoàn tiền hiện là mô phỏng. Quy trình nội bộ này không thay thế quyền lợi bắt buộc của khách hàng khi triển khai bán thật.'
  ],
  'thanh-toan': [
    'Chính sách thanh toán',
    'Các phương thức hiện có: COD, VNPay, MoMo, chuyển khoản (online mô phỏng). Không nhập thông tin thẻ hoặc chuyển tiền thật.',
    'Đơn online có 10 phút thanh toán kể từ khi tạo; trong thời gian này hàng được giữ, hết hạn sẽ tự hủy, giải phóng hàng và lượt voucher nếu còn hiệu lực. Kiểm tra tổng tiền và phí giao trước khi xác nhận.'
  ],
  'bao-hanh': [
    'Chính sách bảo hành',
    'Với đơn đã hoàn tất, khách có thể gửi yêu cầu bảo hành theo sản phẩm trong chi tiết đơn hàng và đính kèm ảnh nếu cần. Nhân viên kiểm tra trước khi trưởng nhóm quyết định sửa chữa hoặc từ chối có lý do.',
    'Thời hạn và phạm vi bảo hành thực tế phụ thuộc từng model, điều kiện nhà sản xuất và chứng từ mua; thời hạn đã xác nhận được lưu tại thời điểm đặt hàng. Đối với đơn cũ chưa có dữ liệu, nhân viên đối chiếu chứng từ trước khi quyết định.'
  ],
  'quyen-rieng-tu': [
    'Chính sách quyền riêng tư',
    'Thông tin tài khoản, địa chỉ và đơn hàng dùng để thực hiện chức năng mua hàng, giao hàng và hỗ trợ.',
    'Lịch sử xem gần đây được lưu riêng theo tài khoản; khách có thể xóa hoặc tắt lưu lịch sử trong Thông tin cá nhân. Theo dõi hành vi dành cho AI tuân theo lựa chọn cá nhân hóa riêng.',
    'Không nhập dữ liệu bí mật vào chatbot. Liên hệ qua chức năng hỗ trợ để yêu cầu xử lý dữ liệu tài khoản.'
  ],
  'ai': [
    'Quyền riêng tư và AI',
    'AI tư vấn dùng thông tin catalog và câu hỏi để hỗ trợ lựa chọn. Gemini có thể phản hồi sai hoặc không khả dụng; giá, tồn kho và điều kiện mua cần kiểm tra tại trang sản phẩm.',
    'Tùy chọn cá nhân hóa trong AI tư vấn độc lập với lịch sử xem. AI không tự thanh toán hoặc tự xác nhận giao dịch.'
  ],
  'dieu-khoan': [
    'Điều khoản dịch vụ',
    'Sử dụng tài khoản và thông tin giao hàng hợp lệ. Không spam API, giả mạo giao dịch hoặc can thiệp hệ thống.',
    'Giá và tồn kho được xác nhận tại thời điểm đặt mua. Hình ảnh/âm thanh ghi chú minh họa không phải bản ghi chính xác của mọi model. Các giao dịch online là mô phỏng.'
  ],
  'mua-hang': [
    'Hướng dẫn mua hàng',
    'Tìm kiếm nhạc cụ, xem chi tiết, chọn biến thể và số lượng. Có thể so sánh tối đa 3 mẫu trước khi thêm vào giỏ.',
    'Đăng nhập, chọn các sản phẩm cần mua, địa chỉ giao và phương thức thanh toán. Kiểm tra thông tin rồi xác nhận đặt hàng. Theo dõi ở Đơn đã mua.'
  ],
  'faq': [
    'Câu hỏi thường gặp',
    'Có thể nghe thử không? — Trang chi tiết có âm thanh minh họa nếu có dữ liệu.',
    'Có thể so sánh nhiều mẫu không? — Chọn tối đa 3 nhạc cụ cùng hoặc khác dòng tại trang chi tiết, trang chủ hoặc danh sách sản phẩm.',
    'Đơn online hết hạn thì sao? — Đơn chưa thanh toán được tự hủy sau 10 phút.',
    'Làm sao gửi yêu cầu đổi trả? — Mở chi tiết đơn đã giao, gửi khiếu nại trước khi hoàn tất và trong thời hạn 7 ngày.'
  ]
};
const product = (id, q = '') => '/products?categoryId=' + id + (q ? '&q=' + encodeURIComponent(q) : '');
const policy = slug => '/policy/' + slug;
const cols = [
  [
    'ĐÀN PIANO',
    [
      ['Piano điện', product(2, 'Piano điện')],
      ['Piano cơ', product(2, 'Piano cơ')],
      ['Grand piano', product(2, 'Grand piano')],
      ['Piano Yamaha', product(2, 'Yamaha')],
      ['Piano giá dưới 10 triệu', product(2) + '&maxPrice=9999999']
    ]
  ],
  [
    'NHẠC CỤ',
    [
      ['Guitar acoustic', product(1, 'Acoustic')],
      ['Guitar classic', product(1, 'Classic')],
      ['Guitar điện', product(1, 'Guitar điện')],
      ['Đàn organ', product(3)],
      ['Ukulele', product(6)],
      ['Violin & cello', product(5)],
      ['Kèn saxophone', product(7, 'Saxophone')],
      ['Kèn & sáo', product(7)],
      ['Trống & bộ gõ', product(4)],
      ['Thiết bị âm thanh', product(10)]
    ]
  ],
  [
    'KINH NGHIỆM',
    [
      ['Chọn mua piano', '/articles?topic=piano'],
      ['Chọn mua guitar', '/articles?topic=guitar'],
      ['Chọn mua guitar điện', '/articles?topic=guitar điện'],
      ['Chọn mua trống', '/articles?topic=trống'],
      ['Chọn mua ukulele', '/articles?topic=ukulele'],
      ['Chọn mua saxophone', '/articles?topic=saxophone'],
      ['Chọn thiết bị âm thanh', '/articles?topic=âm thanh'],
      ['AI tư vấn', '/ai'],
      ['Hướng dẫn mua hàng', policy('mua-hang')],
      ['Hướng dẫn thanh toán', policy('thanh-toan')],
      ['Câu hỏi thường gặp', policy('faq')]
    ]
  ],
  [
    'HỖ TRỢ',
    [
      ['Giới thiệu cửa hàng', policy('gioi-thieu')],
      ['Liên hệ', policy('lien-he')],
      ['Hỗ trợ khách hàng', policy('lien-he')],
      ['Chính sách vận chuyển', policy('van-chuyen')],
      ['Chính sách đổi trả', policy('doi-tra')],
      ['Chính sách bảo hành', policy('bao-hanh')],
      ['Chính sách thanh toán', policy('thanh-toan')],
      ['Chính sách quyền riêng tư', policy('quyen-rieng-tu')],
      ['Điều khoản dịch vụ', policy('dieu-khoan')],
      ['Quyền riêng tư và AI', policy('ai')]
    ]
  ]
];
export function StoreFooter() {
  return <footer className="footer ms-store-footer">
    <div className="container">
      <div className="ms-footer-intro">
        <Link className="logo" to="/"><Guitar /> music<span className="brand-accent">store.</span></Link>
        <p>Chạm vào âm nhạc. Đánh thức đam mê.</p>
      </div>
      <div className="ms-footer-columns">
        {cols.map(([head, links]) => <section key={head}>
          <h3>
            {head}
          </h3>
          {links.map(([label, to]) => <Link key={label} to={to}>
            {label}
          </Link>)}
        </section>)}
      </div>
      <div className="footnote ms-footer-bottom">
        <span>© 2026 MusicStore</span>
        <span>Website thử nghiệm · Thanh toán online mô phỏng</span>
        <Link to="/account">Tài khoản</Link>
      </div>
    </div>
  </footer>;
}
export default function StorePolicy() {
  const {
    slug
  } = useParams(),
    {
      user
    } = useAuth(),
    page = policies[slug];
  if (!page) return <div className="container section">
    <h1>Không tìm thấy nội dung</h1>
    <Link to="/">Về trang chủ</Link>
  </div>;
  return <div className="container section ms-policy-page">
    <nav className="ms-crumb">
      <Link to="/">Trang chủ</Link>
      <span>›</span>
      <span>
        {page[0]}
      </span>
    </nav>
    <div className="ms-policy-layout">
      <aside className="panel">
        <h3>Thông tin & hỗ trợ</h3>
        {Object.entries(policies).map(([id, p]) => <Link key={id} className={id === slug ? 'selected' : ''} to={policy(id)}>
          {p[0]}
        </Link>)}
      </aside>
      <article className="panel">
        <span className="eyebrow dark">MUSICSTORE · HỖ TRỢ</span>
        <h1>
          {page[0]}
        </h1>
        {page.slice(1).map((t, i) => <p key={i}>
          {t}
        </p>)}
        <div className="ms-case-actions">
          <Link className="btn primary" to={user?.role === 'CUSTOMER' ? '/chat' : '/login'}>Hỗ trợ khách hàng <ArrowRight size={16} /></Link>
          <Link className="btn outline" to="/products">Khám phá nhạc cụ</Link>
        </div>
      </article>
    </div>
  </div>;
}
