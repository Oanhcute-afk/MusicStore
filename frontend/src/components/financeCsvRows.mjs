export function financeCsvRows(d, from, to, rows) {
    return [
        ['Từ', from, 'Đến', to],
        ['Doanh thu thuần', d.revenue],
        ['Giá vốn', d.cost ?? 'Chưa đủ'],
        ['Lợi nhuận gộp', d.profit ?? 'Chưa đủ'],
        ['Tổng hoàn trong kỳ', d.periodRefunds],
        ['Hoàn theo hồ sơ trong kỳ', d.periodCaseRefunds],
        ['Hoàn đơn hủy trong kỳ', d.periodCancellationRefunds],
        ['Tháng', 'Doanh thu', 'Giá vốn', 'Dòng thiếu giá vốn'],
        ...rows.map(r => [r.month, r.revenue, r.cost ?? 'Chưa đủ', r.unknownLines])
    ];
}
