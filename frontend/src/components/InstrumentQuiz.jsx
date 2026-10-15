import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Sparkles } from 'lucide-react';
import '../customer-upgrade.css';
export default function InstrumentQuiz() {
  const [kind, K] = useState('Guitar'),
    [level, L] = useState('Mới bắt đầu'),
    [budget, B] = useState('Dưới 5 triệu'),
    [purpose, P] = useState('Học và luyện tập');
  const nav = useNavigate();
  return <section className="panel form-panel ms-upgrade-quiz">
    <span className="eyebrow dark">TƯ VẤN THEO NHU CẦU</span>
    <h2><Sparkles size={22} /> Tìm nhạc cụ phù hợp với bạn</h2>
    <p>Chọn nhạc cụ, trình độ, ngân sách và mục đích sử dụng.</p>
    <form
      onSubmit={e => {
        e.preventDefault();
        nav('/ai?q=' + encodeURIComponent(`Tư vấn ${kind === 'Chưa xác định' ? 'nhạc cụ phù hợp' : kind} cho người ${level.toLowerCase()}, ngân sách ${budget}, mục đích ${purpose.toLowerCase()}. Kiểm tra giá và tồn kho thực tế.`));
      }}
    >
      <div className="ms-upgrade-grid">
        <fieldset>
          <legend>Nhạc cụ bạn quan tâm</legend>
          {[
            'Guitar',
            'Piano',
            'Keyboard & Organ',
            'Ukulele',
            'Violin',
            'Trống',
            'Kèn & Sáo',
            'Thiết bị âm thanh',
            'Chưa xác định'
          ].map(x => <label key={x} className="ms-upgrade-radio">
            <input
              type="radio"
              name="quiz-kind"
              checked={kind === x}
              onChange={() => K(x)}
            />
            {x}
          </label>)}
        </fieldset>
        <div>
          <label>Trình độ<select value={level} onChange={e => L(e.target.value)}>
            {['Mới bắt đầu', 'Trung cấp', 'Nâng cao'].map(x => <option key={x}>
              {x}
            </option>)}
          </select></label>
          <label>Ngân sách<select value={budget} onChange={e => B(e.target.value)}>
            {['Dưới 3 triệu', 'Dưới 5 triệu', '5–10 triệu', '10–20 triệu', '20–50 triệu', 'Trên 50 triệu'].map(x => <option key={x}>
              {x}
            </option>)}
          </select></label>
          <label>Mục đích<select value={purpose} onChange={e => P(e.target.value)}>
            {['Học và luyện tập', 'Đệm hát', 'Biểu diễn', 'Thu âm', 'Mua làm quà'].map(x => <option key={x}>
              {x}
            </option>)}
          </select></label>
          <button className="btn primary full">Tìm nhạc cụ phù hợp →</button>
        </div>
      </div>
    </form>
  </section>;
}
