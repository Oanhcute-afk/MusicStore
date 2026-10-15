import { EXPANDED_PRODUCTS, expandedProductFor } from './expandedProductContent';
/**
 * Những câu hỏi thường gặp dành riêng cho 20 sản phẩm seed MusicStore.
 * Dựa trên nội dung biên tập của bản vá Chi tiết 20 sản phẩm (7 mục), KHÔNG
 * tự khẳng định những thông số kỹ thuật hoặc vật phẩm đóng hộp chưa có dữ liệu.
 * Khi thêm sản phẩm mới hoặc đổi slug, dùng FAQ dự phòng an toàn.
 * Chỉ phục vụ giao diện; không ghi vào MariaDB hoặc Redis.
 */
const FAQ_BY_ID = {
  1: [
    ['Yamaha F310 phù hợp với người mới học guitar không?', 'Có. Theo mô tả tại MusicStore, đây là guitar acoustic hướng đến người mới, phù hợp tập hợp âm mở, rải dây và đệm hát cơ bản.'],
    ['Yamaha F310 có cần cắm ampli để chơi không?', 'Không bắt buộc. Đàn acoustic tạo tiếng từ dây và thùng đàn; bạn có thể luyện tập bằng âm thanh tự nhiên của đàn.'],
    ['Khi thử Yamaha F310 nên kiểm tra những gì?', 'Hãy bấm các hợp âm thông dụng, thử từng nốt ở nhiều ngăn và kiểm tra độ cao dây (action), tiếng rè cùng cảm giác ôm đàn.'],
    ['Yamaha F310 có sẵn bao đàn, capo và máy lên dây không?', 'Chưa có danh sách phụ kiện bàn giao cho từng model trong dữ liệu MusicStore. Bạn nên xác nhận trực tiếp với cửa hàng trước khi mua.']
  ],
  2: [
    ['Fender FA-125 dành cho người mới bắt đầu được không?', 'Có. Đây là guitar acoustic sáu dây theo mô tả cửa hàng, phù hợp luyện hợp âm và đệm hát cơ bản.'],
    ['Dáng dreadnought của Fender FA-125 có điểm gì cần lưu ý?', 'Dreadnought là dáng thùng tương đối lớn. Người có vóc dáng nhỏ nên thử tư thế ngồi và ôm đàn để xem có thoải mái không.'],
    ['Fender FA-125 có cần loa hoặc ampli khi luyện tập?', 'Không bắt buộc khi luyện guitar acoustic thông thường, vì đàn tạo âm thanh trực tiếp từ thùng đàn.'],
    ['Nên chuẩn bị gì khi bắt đầu học với FA-125?', 'Có thể cân nhắc máy lên dây, bao đàn đúng cỡ và bộ dây dự phòng; cần hỏi cửa hàng xem các món này có trong bộ bán hay không.']
  ],
  3: [
    ['Ibanez GRX70QA có chơi được khi không kết nối ampli?', 'Bạn vẫn có thể gảy dây để luyện ngón, nhưng để nghe trọn chất tiếng guitar điện thì nên kết nối với ampli hoặc thiết bị âm thanh tương thích.'],
    ['Các màu của Ibanez GRX70QA có cùng giá và tồn kho không?', 'Không nhất thiết. MusicStore quản lý từng biến thể theo SKU; hãy chọn màu cụ thể để xem giá và số lượng đang có.'],
    ['Ibanez GRX70QA phù hợp nhu cầu chơi nhạc nào?', 'Theo nội dung tư vấn của cửa hàng, mẫu guitar điện này thích hợp luyện riff, giai điệu và khám phá các cách xử lý tiếng qua thiết bị ngoài.'],
    ['Có cần mua thêm dây cáp khi chọn GRX70QA không?', 'Dây cáp nhạc cụ thường cần khi kết nối guitar với ampli. Tình trạng cáp có đi kèm sản phẩm hay không cần được cửa hàng xác nhận.']
  ],
  4: [
    ['Cordoba C1M dùng dây nylon hay dây kim loại?', 'Theo mô tả MusicStore, Cordoba C1M là guitar classic sử dụng dây nylon.'],
    ['Có thể thay dây nylon của Cordoba C1M bằng dây thép không?', 'Không nên tự thay dây thép nếu nhà sản xuất không cho phép, vì mức căng dây và thiết kế đàn classic có thể khác đàn acoustic dây thép.'],
    ['Cordoba C1M có phù hợp cho người bắt đầu học đàn?', 'Có. Mẫu này được cửa hàng định hướng cho người mới và phù hợp các bài luyện ngón, hợp âm hoặc giai điệu cơ bản.'],
    ['Đàn classic Cordoba C1M có cần ampli khi tập?', 'Không bắt buộc, vì đàn tạo âm thanh bằng dây và thùng đàn. Nếu có nhu cầu khuếch đại, hãy kiểm tra khả năng kết nối của đúng phiên bản.']
  ],
  5: [
    ['Yamaha P-145 có bao nhiêu phím?', 'Dữ liệu MusicStore ghi Yamaha P-145 là piano điện 88 phím, phù hợp những bài học cần dải bàn phím đầy đủ.'],
    ['Người mới học piano có thể dùng Yamaha P-145 không?', 'Có thể. Nội dung sản phẩm hướng đến nhiều trình độ, bao gồm luyện đọc nốt, phối hợp hai tay và các bài piano cơ bản.'],
    ['Yamaha P-145 có phải lên dây như piano cơ không?', 'Không. Piano điện tạo tiếng bằng hệ thống điện tử nên không cần công đoạn lên dây cơ học định kỳ như piano acoustic.'],
    ['Yamaha P-145 có kèm chân đàn, ghế và pedal không?', 'Thông tin đóng hộp chưa được xác nhận trong database MusicStore. Hãy hỏi cửa hàng về đúng bộ bán, mẫu pedal và chân đàn tương thích.']
  ],
  6: [
    ['Casio CDP-S110 có thích hợp với người mới học piano?', 'Có. MusicStore đang giới thiệu mẫu piano điện này cho người bắt đầu làm quen phím đàn, nhịp điệu và kỹ thuật hai tay.'],
    ['Nên thử điều gì trước khi chọn Casio CDP-S110?', 'Hãy thử các phím ở nhiều vùng âm, cảm nhận lực bấm và nghe tiếng ở mức âm lượng thường dùng.'],
    ['Piano điện Casio CDP-S110 có cần lên dây như piano cơ không?', 'Không. Piano điện dùng hệ thống phát âm thanh điện tử nên không cần lên dây cơ học như piano acoustic.'],
    ['Có thể dùng loại pedal hoặc giá đàn nào với CDP-S110?', 'Bạn cần đối chiếu chuẩn kết nối và phụ kiện dành cho đúng model. Dữ liệu hiện tại chưa xác nhận những món có sẵn trong hộp.']
  ],
  7: [
    ['Roland FP-10 có bao nhiêu phím?', 'Theo dữ liệu MusicStore, Roland FP-10 là piano điện 88 phím.'],
    ['Roland FP-10 phù hợp người học ở trình độ nào?', 'Cửa hàng đang phân loại sản phẩm cho người đã có nền tảng; người mới vẫn nên thử trực tiếp và hỏi giáo viên xem có hợp nhu cầu học hay không.'],
    ['Polyphony trong piano điện là gì?', 'Đó là giới hạn số nốt có thể phát đồng thời. Số polyphony cụ thể của FP-10 cần đối chiếu tài liệu nhà sản xuất, không nên tự đoán.'],
    ['Roland FP-10 có kèm tai nghe hoặc pedal không?', 'MusicStore chưa có dữ liệu xác nhận bộ phụ kiện đóng hộp của model này. Bạn nên hỏi nhân viên và kiểm tra khả năng tương thích trước khi mua.']
  ],
  8: [
    ['Yamaha PSR-E383 có bao nhiêu phím?', 'Theo mô tả MusicStore, PSR-E383 là keyboard 61 phím, hướng đến người mới học.'],
    ['Keyboard Yamaha PSR-E383 khác gì piano điện 88 phím?', 'Keyboard 61 phím có dải phím ngắn hơn và thường nhấn mạnh sự đa dụng khi học giai điệu, hợp âm, đệm nhạc; piano điện 88 phím phù hợp hơn khi cần toàn dải bàn phím piano.'],
    ['Người mới học có thể bắt đầu với PSR-E383 không?', 'Có. Bạn có thể học các bài nhập môn, luyện đọc nốt, nhịp điệu và hợp âm trên đàn.'],
    ['PSR-E383 có kèm bộ nguồn, giá đàn không?', 'Danh mục phụ kiện đi kèm chưa được xác nhận trong dữ liệu MusicStore; hãy kiểm tra đúng gói bán và thông số nguồn trước khi sử dụng.']
  ],
  9: [
    ['Casio CT-S300 phù hợp với người mới học không?', 'Có. MusicStore mô tả CT-S300 là keyboard 61 phím di động hướng tới người mới.'],
    ['Casio CT-S300 có thay thế piano 88 phím trong mọi bài học không?', 'Không hoàn toàn. Đàn 61 phím thuận tiện cho nhiều bài học cơ bản, nhưng không có toàn bộ dải 88 phím cho các tác phẩm yêu cầu âm vực rộng.'],
    ['Khi mang CT-S300 đi học cần chú ý gì?', 'Nên kiểm tra kích thước, nguồn điện, túi bảo vệ và độ chắc chắn của giá đặt đàn.'],
    ['Casio CT-S300 chạy pin hay chỉ dùng nguồn điện?', 'Thông tin nguồn điện của đúng phiên bản chưa có trong dữ liệu cửa hàng. Hãy đối chiếu hướng dẫn chính thức hoặc hỏi nhân viên trước khi mua.']
  ],
  10: [
    ['Roland TD-02K là trống điện hay trống cơ?', 'Roland TD-02K được MusicStore phân loại là bộ trống điện, sử dụng pad và hệ thống điện tử để tạo tiếng trống.'],
    ['Bộ trống TD-02K phù hợp người mới không?', 'Có. Theo mô tả cửa hàng, TD-02K hướng tới người mới luyện nhịp, phối hợp tay chân và các mẫu tiết tấu cơ bản.'],
    ['Có thể tập TD-02K mà không làm phiền người khác không?', 'Trống điện có thể thuận tiện hơn khi kiểm soát âm lượng, nhưng tiếng gõ lên pad, pedal và sàn vẫn có thể phát ra; nên cân nhắc thảm giảm rung.'],
    ['TD-02K có kèm ghế, tai nghe, dùi trống không?', 'Chưa có dữ liệu xác nhận trọn bộ phụ kiện đi kèm. Bạn nên yêu cầu cửa hàng liệt kê từng món trong gói bán cụ thể.']
  ],
  11: [
    ['Pearl Roadshow là trống acoustic hay trống điện?', 'Theo nội dung sản phẩm, Pearl Roadshow là bộ trống acoustic, tạo tiếng bằng mặt trống và thân trống.'],
    ['Bộ Pearl Roadshow có phù hợp luyện ở căn hộ nhỏ?', 'Trống acoustic có âm lượng tự nhiên khá lớn. Nếu tập trong không gian hạn chế, hãy cân nhắc cách âm hoặc phụ kiện giảm âm phù hợp.'],
    ['Khi chọn Pearl Roadshow cần kiểm tra những gì?', 'Nên kiểm tra tình trạng mặt trống, thân trống, độ chắc chắn của chân đế, pedal và danh sách các bộ phận được bán kèm.'],
    ['Pearl Roadshow có gồm cymbal, dùi trống và ghế không?', 'Thông tin chính xác về bộ bán chưa được xác nhận trong database MusicStore; hãy yêu cầu nhân viên xác nhận bằng danh sách bàn giao.']
  ],
  12: [
    ['Yamaha V5SC 4/4 nghĩa là gì?', 'Ký hiệu 4/4 chỉ kích cỡ violin; khi chọn đàn vẫn cần xem độ dài tay và tư thế người sử dụng.'],
    ['Yamaha V5SC 4/4 có hợp người mới học không?', 'Có. MusicStore phân loại mẫu violin này cho người mới bắt đầu học kỹ thuật kéo vĩ và luyện cao độ.'],
    ['Chọn violin cỡ 4/4 chỉ cần dựa vào tuổi không?', 'Không. Kích cỡ đàn nên được kiểm tra theo sải tay và tư thế để người chơi cầm đàn, kéo vĩ thoải mái.'],
    ['Yamaha V5SC 4/4 có kèm vĩ, nhựa thông và hộp không?', 'Cửa hàng chưa xác nhận các món có trong bộ sản phẩm trên dữ liệu hiện tại. Bạn nên hỏi trước để chuẩn bị đầy đủ cho buổi học.']
  ],
  13: [
    ['Suzuki NS-20 có phù hợp để bắt đầu học violin?', 'Có. Theo phần giới thiệu của MusicStore, đây là violin học tập hướng tới người mới.'],
    ['Suzuki NS-20 có kích cỡ violin bao nhiêu?', 'Hồ sơ sản phẩm hiện chưa xác nhận kích cỡ. Bạn nên xem thuộc tính đúng biến thể hoặc hỏi cửa hàng trước khi chọn.'],
    ['Violin Suzuki NS-20 phát âm thanh bằng cách nào?', 'Violin thường tạo tiếng khi kéo vĩ làm dây rung và truyền dao động qua ngựa đàn vào thân đàn.'],
    ['Có nhất thiết phải dùng nhựa thông khi kéo vĩ không?', 'Lông vĩ thường cần nhựa thông để tạo độ bám với dây. Hãy dùng loại phù hợp và kiểm tra phụ kiện thực tế trước khi mua.']
  ],
  14: [
    ['Ukulele Kala KA-15S thuộc kích cỡ nào?', 'Theo mô tả cửa hàng, KA-15S là ukulele soprano bốn dây, có dáng nhỏ gọn.'],
    ['Kala KA-15S có phù hợp người mới học không?', 'Có. Ukulele soprano bốn dây phù hợp luyện các hợp âm nhập môn và đệm hát nhẹ nhàng.'],
    ['Ukulele Kala KA-15S có lên dây giống guitar không?', 'Không. Ukulele có bốn dây và cách lên dây thông dụng khác guitar sáu dây; cần dùng hướng dẫn riêng cho ukulele.'],
    ['Bao đàn guitar có dùng vừa Kala KA-15S không?', 'Không nên mặc định. Bạn nên chọn bao theo kích cỡ ukulele soprano và hỏi cửa hàng về phụ kiện có bán kèm.']
  ],
  15: [
    ['Ukulele Kala KA-C là soprano hay concert?', 'Kala KA-C được MusicStore mô tả là ukulele concert bốn dây, có kích thước lớn hơn soprano thông thường.'],
    ['Kala KA-C phù hợp với người mới không?', 'Có. Theo thông tin cửa hàng, đây là ukulele hướng đến người mới bắt đầu học hợp âm và đệm hát.'],
    ['Concert có gì khác soprano khi bấm hợp âm?', 'Dáng concert thường cho không gian bấm phím rộng hơn soprano; cảm giác thực tế còn tùy tay người chơi và thiết lập đàn.'],
    ['Có thể dùng dây và bao của soprano cho KA-C không?', 'Không nên mặc định tương thích. Hãy chọn bộ dây và bao đúng kích cỡ concert, đồng thời xác nhận gói phụ kiện thực tế.']
  ],
  16: [
    ['Yamaha YRS-24B thuộc loại sáo nào?', 'Theo dữ liệu MusicStore, đây là sáo recorder dùng trong học tập, làm bằng nhựa ABS.'],
    ['Sáo Yamaha YRS-24B có phù hợp với học sinh không?', 'Có. Nội dung sản phẩm định hướng cho học sinh và người mới học cách lấy hơi, thế bấm và giai điệu đơn giản.'],
    ['Có thể vệ sinh recorder YRS-24B bằng cách nào?', 'Hãy làm theo hướng dẫn vệ sinh đúng model, dùng dụng cụ lau phù hợp và làm khô trước khi cất; không tự áp dụng nhiệt độ cao khi chưa được nhà sản xuất hướng dẫn.'],
    ['Sáo YRS-24B có cần ampli hay loa ngoài không?', 'Không. Recorder tạo âm thanh nhờ luồng hơi và cấu tạo ống sáo, không cần khuếch đại điện để luyện tập thông thường.']
  ],
  17: [
    ['Suzuki Folkmaster có bao nhiêu lỗ?', 'MusicStore mô tả đây là harmonica 10 lỗ. Số lỗ không đồng nghĩa số lượng nốt nhạc phát ra.'],
    ['Harmonica Suzuki Folkmaster có phù hợp người mới không?', 'Có. Mẫu này được định hướng cho người mới học thổi/hút hơi và các giai điệu đơn giản.'],
    ['Harmonica 10 lỗ có cần chọn giọng (key) không?', 'Có. Giọng kèn ảnh hưởng các cao độ có thể chơi; hãy kiểm tra đúng biến thể và hướng dẫn bài học trước khi đặt mua.'],
    ['Làm thế nào để bảo quản harmonica?', 'Sau khi chơi nên làm khô và cất trong hộp bảo vệ; vệ sinh theo hướng dẫn chính hãng để tránh hư lưỡi gà.']
  ],
  18: [
    ['Đàn tranh trong MusicStore có bao nhiêu dây?', 'Theo dữ liệu cửa hàng, đây là đàn tranh truyền thống Việt Nam có 17 dây.'],
    ['Đàn tranh 17 dây dành cho đối tượng nào?', 'Hồ sơ MusicStore đang định hướng sản phẩm cho người có nền tảng trung cấp. Người mới nên tham khảo giáo viên về kích cỡ và lộ trình học.'],
    ['Đàn tranh tạo các sắc thái nhạc bằng cách nào?', 'Người chơi có thể gảy dây và phối hợp kỹ thuật nhấn, rung để thay đổi cao độ và sắc thái.'],
    ['Móng gảy và dụng cụ lên dây có sẵn khi mua không?', 'Danh mục phụ kiện đi kèm chưa được xác nhận trong database; hãy hỏi rõ cửa hàng về bộ móng, bao đàn và dụng cụ lên dây.']
  ],
  19: [
    ["D'Addario EJ16 là đàn guitar hay phụ kiện?", 'Đây là bộ dây dùng thay thế cho guitar acoustic, không phải một cây đàn hoàn chỉnh.'],
    ["Có thể lắp D'Addario EJ16 lên mọi loại guitar không?", 'Không nên mặc định. Phải đối chiếu đúng loại guitar, quy cách bộ dây và mức căng dây khuyến nghị của nhà sản xuất đàn.'],
    ["Khi nào nên thay bộ dây guitar EJ16?", 'Có thể cân nhắc thay khi dây xuống âm, khó lên dây ổn định hoặc bị oxy hóa; thời gian thay phụ thuộc tần suất chơi và điều kiện bảo quản.'],
    ["MusicStore có công bố cỡ dây chi tiết của EJ16 chưa?", 'Bản dữ liệu hiện tại chưa ghi đầy đủ cỡ dây. Bạn nên đối chiếu nhãn sản phẩm và thông số từ hãng trước khi mua.']
  ],
  20: [
    ['Yamaha THR10II là nhạc cụ hay thiết bị âm thanh?', 'Đây là ampli guitar, có nhiệm vụ khuếch đại và phát tiếng nhạc cụ khi kết nối với nguồn tín hiệu phù hợp.'],
    ['Có thể dùng Yamaha THR10II riêng mà không có guitar không?', 'Thiết bị có thể có những chức năng âm thanh khác tùy cấu hình, nhưng nhu cầu chính được giới thiệu tại MusicStore là làm ampli cho guitar.'],
    ['THR10II có thể kết nối tai nghe hoặc thiết bị ghi âm không?', 'Cần kiểm tra cổng kết nối và khả năng hỗ trợ thực tế của đúng phiên bản; database hiện chưa lưu đầy đủ thông số này.'],
    ['Khi mua ampli Yamaha THR10II cần kiểm tra điều gì?', 'Hãy kiểm tra nguồn điện, cáp phù hợp, cổng kết nối, công suất được hãng công bố và nhu cầu đặt ampli trong phòng.']
  ]
};

// Tránh dùng FAQ cũ nếu Admin đổi sản phẩm nhưng giữ nguyên ID.
const ORIGINAL_SLUGS = {
  1: 'guitar-yamaha-f310', 2: 'guitar-fender-fa125', 3: 'guitar-ibanez-grx70qa',
  4: 'guitar-cordoba-c1m', 5: 'piano-yamaha-p145', 6: 'piano-casio-cdps110',
  7: 'piano-roland-fp10', 8: 'keyboard-yamaha-psre383', 9: 'keyboard-casio-cts300',
  10: 'trong-roland-td02k', 11: 'trong-pearl-roadshow', 12: 'violin-yamaha-v5sc',
  13: 'violin-suzuki-ns20', 14: 'ukulele-kala-ka15s', 15: 'ukulele-kala-kac',
  16: 'sao-yamaha-yrs24b', 17: 'harmonica-suzuki', 18: 'dan-tranh-17-day',
  19: 'day-guitar-ej16', 20: 'ampli-yamaha-thr10ii'
};

export function faqForProduct(product) {
  const expanded = expandedProductFor(product);
  if (expanded) return expanded.faq;
  const id = Number(product?.id);
  const isSeed = !product?.slug || product.slug === ORIGINAL_SLUGS[id];
  if (isSeed && FAQ_BY_ID[id]) return FAQ_BY_ID[id];
  const name = product?.name || 'sản phẩm này';
  return [
    [`${name} phù hợp với nhu cầu nào?`, 'Hãy đối chiếu mô tả, trình độ được cửa hàng gợi ý và mục đích sử dụng của bạn ở phần thông số sản phẩm.'],
    [`Tôi có thể chọn màu hoặc phiên bản của ${name} không?`, 'Nếu sản phẩm có nhiều biến thể, hãy chọn phiên bản ở phần phía trên để xem giá và tồn kho tương ứng.'],
    [`${name} có đi kèm những phụ kiện nào?`, 'Thông tin bộ phụ kiện bàn giao theo từng model chưa được xác nhận; vui lòng hỏi nhân viên MusicStore trước khi đặt mua.'],
    [`Có thể hỏi thêm về ${name} ở đâu?`, 'Bạn có thể sử dụng mục Đặt câu hỏi ở cuối trang hoặc liên hệ nhân viên trong khu vực Hỗ trợ của MusicStore.']
  ];
}

export const PRODUCT_FAQ_COUNT = Object.keys(FAQ_BY_ID).length + Object.keys(EXPANDED_PRODUCTS).length;
