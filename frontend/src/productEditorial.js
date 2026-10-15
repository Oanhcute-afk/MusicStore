import { EXPANDED_PRODUCTS, expandedProductFor } from './expandedProductContent';
// Nội dung biên tập theo 20 sản phẩm mẫu trong musicstoredb_v2.sql.
// Những thông số kỹ thuật cụ thể CHỈ lấy từ API /catalog/products/:id.
// Không suy đoán công suất, kích thước, cấu tạo chi tiết hay phụ kiện có sẵn.
// Nội dung này là tài liệu tư vấn mua hàng, không thay thế thông số nhà sản xuất.
const ARTICLES = {
  1: {
    intro: 'Yamaha F310 là mẫu guitar acoustic hướng đến nhu cầu học đàn và đệm hát cơ bản. Với cấu trúc đàn thùng và sáu dây, sản phẩm thích hợp cho người muốn làm quen nhịp điệu, hợp âm và kỹ thuật gảy đàn trước khi chọn một hướng chơi chuyên sâu hơn.',
    quick: 'Guitar acoustic 6 dây; chất liệu gỗ theo dữ liệu cửa hàng; định hướng người mới bắt đầu. Phù hợp luyện hợp âm, đệm hát và thực hành ở nhà.',
    highlights: [
      'Thiết kế guitar acoustic: có thể chơi trực tiếp mà không cần bộ khuếch đại âm thanh.',
      'Bộ sáu dây hỗ trợ các thế bấm hợp âm và bài luyện guitar phổ biến.',
      'Định hướng người mới học, phù hợp xây dựng thói quen tập đàn đều đặn.'
    ],
    audience: [
      ['Người mới học guitar', 'Có thể bắt đầu từ hợp âm mở, chuyển hợp âm, quạt chả và rải dây.'],
      ['Người thích đệm hát', 'Dạng guitar acoustic phù hợp luyện tiết tấu và phối hợp với giọng hát.'],
      [
        'Người mua cây đàn đầu tiên',
        'Nên trực tiếp kiểm tra độ cao dây, cảm giác cầm cần và kích cỡ thùng đàn.'
      ]
    ],
    experience: [
      'Đàn acoustic tạo âm thanh bằng dao động dây và thùng đàn, cho phép cảm nhận sự khác biệt giữa gảy nhẹ, gảy mạnh và cách đặt tay phải. Cảm giác bấm dây phụ thuộc nhiều vào thiết lập đàn (action) và tình trạng dây.',
      'Khi thử đàn, hãy chơi cả hợp âm lẫn từng nốt ở nhiều ngăn để nghe độ rõ, độ ngân và kiểm tra tiếng rè. Cảm nhận âm thanh thực tế có thể khác nhau theo không gian và cách chơi.'
    ],
    explain: [
      ['Sáu dây', 'Đây là cấu hình guitar phổ biến để học hợp âm, giai điệu và đệm hát.'],
      [
        'Đàn acoustic',
        'Âm thanh được khuếch đại bởi thùng đàn, không bắt buộc dùng ampli để tập cơ bản.'
      ],
      [
        'Action',
        'Khoảng cách dây đến phím đàn: ảnh hưởng lực bấm, sự thoải mái và khả năng xuất hiện tiếng rè.'
      ]
    ],
    pros: [
      'Dễ tìm giáo trình, hợp âm và bài luyện phù hợp người mới.',
      'Có thể tập tại nhà mà không cần thiết bị khuếch đại riêng.',
      'Phù hợp nhiều mục đích từ luyện ngón đến đệm hát.'
    ],
    cons: [
      'Người mới có thể bị đau đầu ngón khi chưa quen lực bấm.',
      'Đàn acoustic phát ra âm lượng tự nhiên, khó tập thật yên tĩnh như khi cắm tai nghe.',
      'Cần kiểm tra action và lên dây định kỳ để chơi thoải mái.'
    ],
    extras: ['Bao đàn đúng kích thước', 'Máy lên dây và bộ dây thay thế', 'Capo, pick và khăn lau đàn']
  },
  2: {
    intro: 'Fender FA-125 là guitar acoustic có dáng dreadnought theo mô tả sản phẩm. Kiểu thùng này thường được người chơi đệm hát quan tâm vì tạo không gian cộng hưởng rộng, trong khi người mua vẫn nên thử trực tiếp để đánh giá độ vừa tay.',
    quick: 'Guitar acoustic 6 dây, dáng dreadnought, chất liệu gỗ và định hướng người mới bắt đầu.',
    highlights: [
      'Dáng dreadnought nhấn mạnh kiểu đàn thùng truyền thống để chơi hợp âm.',
      'Hệ sáu dây quen thuộc cho bài tập guitar cơ bản và đệm hát.',
      'Lựa chọn đáng cân nhắc cho người muốn một mẫu acoustic để chơi lâu dài.'
    ],
    audience: [
      ['Người thích đệm hát', 'Phù hợp luyện tiết tấu quạt chả, các vòng hợp âm thông dụng.'],
      [
        'Người mới có vóc dáng phù hợp',
        'Nên thử tư thế ôm đàn vì thùng dreadnought có thể chiếm nhiều không gian hơn các dáng nhỏ.'
      ],
      ['Người luyện tập tại nhà', 'Có thể nghe âm thanh trực tiếp mà không dùng ampli.']
    ],
    experience: [
      'Thùng đàn dreadnought thường hướng tới tiếng đàn đầy đặn khi chơi hợp âm. Tuy nhiên độ cân bằng dải âm còn phụ thuộc bộ dây, kỹ thuật gảy và từng cây đàn cụ thể.',
      'Hãy thử rải hợp âm chậm, quạt nhịp và kiểm tra độ cao dây ở các ngăn giữa để đánh giá sự thoải mái.'
    ],
    explain: [
      ['Dreadnought', 'Kiểu dáng thùng guitar tương đối lớn, phổ biến với người chơi đệm hát.'],
      ['Số dây', 'Sáu dây giúp sử dụng hệ thống hợp âm và giáo trình guitar thông dụng.'],
      [
        'Vật liệu gỗ',
        'Đặc tính của đàn thùng chịu ảnh hưởng bởi cấu tạo và loại gỗ cụ thể; dữ liệu hiện chưa nêu chi tiết từng bộ phận.'
      ]
    ],
    pros: [
      'Dạng đàn quen thuộc, dễ tìm tài liệu học.',
      'Có thể chơi độc lập không cần loa điện.',
      'Dáng dreadnought thích hợp để thử các lối đệm hát.'
    ],
    cons: [
      'Thùng đàn có thể hơi lớn với một số người chơi nhỏ tuổi.',
      'Cảm giác bấm dây cần thời gian làm quen.',
      'Chưa có thông số chi tiết về gỗ mặt đàn và phần cứng trong dữ liệu cửa hàng.'
    ],
    extras: ['Bao đàn cho dáng dreadnought', 'Capo và máy lên dây', 'Pick, bộ dây dự phòng và khăn mềm']
  },
  3: {
    intro: 'Ibanez GRX70QA là guitar điện dành cho người muốn thử các phong cách có hiệu ứng và chơi cùng thiết bị khuếch đại. Dữ liệu cửa hàng có nhiều biến thể màu sắc, vì vậy khách có thể lựa chọn theo sở thích và kiểm tra giá, tồn kho của từng phiên bản.',
    quick: 'Guitar điện 6 dây; nhiều biến thể màu; định hướng người chơi trình độ trung cấp theo dữ liệu cửa hàng.',
    highlights: [
      'Guitar điện hỗ trợ khám phá chất âm thông qua ampli và hiệu ứng bên ngoài.',
      'Có nhiều lựa chọn màu sắc trong dữ liệu biến thể hiện tại.',
      'Thiết kế phù hợp luyện riff, giai điệu và kỹ thuật chơi bằng pick.'
    ],
    audience: [
      [
        'Người muốn chơi guitar điện',
        'Thích âm sắc có thể thay đổi theo ampli, thiết bị xử lý và cách đánh.'
      ],
      ['Người đã có nền tảng guitar', 'Có thể tiếp tục luyện độ chính xác, palm-mute và các bài riff.'],
      [
        'Người thích tùy chỉnh bộ thiết bị',
        'Cần tính thêm ngân sách cho ampli, cáp kết nối và các phụ kiện.'
      ]
    ],
    experience: [
      'Guitar điện thường cho cảm giác khác đàn acoustic khi phối hợp dây, cần đàn và bộ khuếch đại. Chất âm nghe được phụ thuộc rất lớn vào ampli, hiệu ứng và thiết lập âm lượng.',
      'Khi thử, nên kiểm tra lần lượt từng âm ở các vị trí trên cần đàn, độ ổn định khi lên dây và mức độ thoải mái khi chơi đứng/ngồi.'
    ],
    explain: [
      ['Guitar điện', 'Sử dụng hệ thống thu tín hiệu đưa tới ampli hoặc thiết bị ghi âm để phát tiếng.'],
      ['Biến thể màu', 'Mỗi biến thể là một SKU riêng, có thể có giá và tồn kho khác nhau.'],
      [
        'Thiết lập âm thanh',
        'EQ, gain và hiệu ứng ở ampli ảnh hưởng mạnh đến âm sắc, không nên quy toàn bộ cho bản thân cây đàn.'
      ]
    ],
    pros: [
      'Linh hoạt thử nhiều phong cách thông qua thiết bị âm thanh.',
      'Có lựa chọn màu giúp cá nhân hóa ngoại hình.',
      'Phù hợp luyện kỹ thuật gảy và riff.'
    ],
    cons: [
      'Cần thiết bị khuếch đại hoặc giao diện âm thanh để trải nghiệm đầy đủ.',
      'Ngân sách thực tế có thể tăng do cáp, ampli và phụ kiện.',
      'Chưa có thông số cấu hình pickup và cầu đàn xác nhận trong database.'
    ],
    extras: [
      'Ampli guitar hoặc tai nghe qua thiết bị tương thích',
      'Dây cáp nhạc cụ, dây đeo và bao đàn',
      'Máy lên dây, pick và dây thay thế'
    ]
  },
  4: {
    intro: 'Cordoba C1M là mẫu guitar classic dùng dây nylon theo mô tả cửa hàng. Đàn thích hợp với người quan tâm các bài tập ngón, giai điệu độc tấu và chất âm mộc ấm áp của guitar cổ điển.',
    quick: 'Guitar classic 6 dây, dây nylon, chất liệu gỗ; dành cho người mới bắt đầu.',
    highlights: [
      'Dây nylon tạo trải nghiệm bấm và gảy khác với guitar acoustic dây kim loại.',
      'Phù hợp học tiết tấu, kỹ thuật tay phải và các bài độc tấu cơ bản.',
      'Không cần hệ thống khuếch đại khi luyện tập ở nhà.'
    ],
    audience: [
      ['Người học guitar cổ điển', 'Muốn bắt đầu với tư thế, bài luyện ngón và bản nhạc cơ bản.'],
      ['Người thích chơi fingerstyle nhẹ nhàng', 'Có thể thử cách gảy trực tiếp bằng đầu ngón tay.'],
      [
        'Người mới ưu tiên cảm giác dây nylon',
        'Dây nylon thường có cảm giác tiếp xúc khác dây thép; nên thử để chọn đúng.'
      ]
    ],
    experience: [
      'Guitar dây nylon thường tạo âm sắc mềm và tròn, phù hợp giai điệu được gảy riêng từng dây. Cảm giác bấm có thể dễ chịu hơn với một số người mới học, nhưng vẫn phụ thuộc thiết lập đàn.',
      'Kiểm tra tiếng các dây trầm/cao, độ cân bằng âm lượng và khoảng cách dây so với phím đàn trước khi chọn.'
    ],
    explain: [
      ['Dây nylon', 'Loại dây phổ biến của guitar classic, khác dây thép về độ căng và cảm giác chạm.'],
      [
        'Đàn classic',
        'Phù hợp các bài luyện ngón và lối chơi cổ điển; kích thước cần đàn có thể khác acoustic.'
      ],
      ['Sáu dây', 'Cho phép học hợp âm, giai điệu và kỹ thuật phối hợp hai tay.']
    ],
    pros: [
      'Thích hợp luyện cách gảy tay phải và bài tập cổ điển.',
      'Âm sắc mộc, không cần thiết bị điện.',
      'Dây nylon là lựa chọn nhiều người mới muốn trải nghiệm.'
    ],
    cons: [
      'Không nên tự thay bộ dây nylon bằng dây thép nếu nhà sản xuất không cho phép.',
      'Không phù hợp mọi nhu cầu chất âm guitar điện hoặc acoustic dây thép.',
      'Cần bảo quản để tránh thay đổi độ ẩm của vật liệu gỗ.'
    ],
    extras: ['Bao đàn classic đúng kích cỡ', 'Bộ dây nylon dự phòng', 'Máy lên dây và giá đỡ đàn']
  },
  5: {
    intro: 'Yamaha P-145 là piano điện có 88 phím theo dữ liệu MusicStore. Người mua có thể dùng sản phẩm để học hệ thống bàn phím đầy đủ, tập kỹ thuật hai tay và luyện bản nhạc piano ở nhiều cấp độ.',
    quick: 'Piano điện 88 phím; phù hợp nhiều trình độ; dữ liệu cửa hàng ghi chất liệu nhựa, kim loại.',
    highlights: [
      'Hệ 88 phím tạo không gian âm vực đầy đủ cho bài luyện piano.',
      'Là piano điện, không cần lên dây cơ học như đàn piano acoustic.',
      'Phù hợp xây dựng nền tảng kỹ thuật bàn phím và luyện tác phẩm.'
    ],
    audience: [
      ['Người mới học piano', 'Muốn luyện đọc nốt, phối hợp hai tay và phát triển kỹ thuật từng bước.'],
      ['Người học theo giáo trình 88 phím', 'Cần đủ vùng âm trầm và âm cao trong các bài tập dài hơn.'],
      [
        'Gia đình bố trí góc học nhạc',
        'Nên đo vị trí đặt đàn, kiểm tra nhu cầu giá đỡ và pedal tương thích.'
      ]
    ],
    experience: [
      'Cảm giác chơi piano điện phụ thuộc cơ chế phím của từng model, độ nhạy lực và thiết lập âm thanh. Nên thử các sắc thái đánh nhẹ–mạnh để đánh giá sự phù hợp.',
      'Âm thanh phát qua hệ thống nghe tương thích; chất âm được cảm nhận khác nhau giữa loa, tai nghe và môi trường phòng. Dữ liệu hiện không ghi rõ loại bàn phím và công suất loa.'
    ],
    explain: [
      ['88 phím', 'Là số phím phổ biến của piano đủ dải, giúp chơi các bản nhạc sử dụng âm vực rộng.'],
      [
        'Độ nhạy lực',
        'Là khả năng âm lượng phản hồi theo lực bấm; cần kiểm tra thông số thực tế của model.'
      ],
      [
        'Pedal',
        'Giúp kiểm soát độ ngân hoặc sắc thái; cần đối chiếu đúng chuẩn kết nối, phụ kiện tương thích.'
      ]
    ],
    pros: [
      'Số phím đầy đủ phục vụ chương trình học piano.',
      'Không cần quy trình lên dây cơ học của piano truyền thống.',
      'Thích hợp bố trí không gian tập luyện trong nhà.'
    ],
    cons: [
      'Trải nghiệm phím và cộng hưởng không hoàn toàn giống piano cơ.',
      'Cần nguồn điện và xem xét bộ chân/giá phù hợp.',
      'Thông số polyphony, công suất, cổng kết nối chưa có trong database nên cần xác minh riêng.'
    ],
    extras: [
      'Giá đàn hoặc chân đàn đúng model',
      'Pedal phù hợp chuẩn kết nối',
      'Ghế piano và tai nghe tương thích'
    ]
  },
  6: {
    intro: 'Casio CDP-S110 là piano điện hướng đến người bắt đầu học đàn. Sản phẩm phù hợp khi khách muốn tập đọc nốt, luyện tiết tấu và làm quen cách phối hợp hai tay trên bàn phím piano.',
    quick: 'Piano điện cho người mới bắt đầu; dữ liệu cửa hàng ghi chất liệu nhựa và xuất xứ Nhật Bản.',
    highlights: [
      'Định hướng người mới học theo phân loại trong hệ thống.',
      'Có thể dùng để học nhạc lý và luyện các bài piano nhập môn.',
      'Giải pháp đàn điện giúp người học tránh việc lên dây cơ học như piano acoustic.'
    ],
    audience: [
      ['Học sinh và người mới chơi', 'Muốn thực hành theo giáo trình và xây dựng nền tảng bàn phím.'],
      [
        'Người tự học',
        'Cần kiểm tra khả năng nghe bằng tai nghe, giá đỡ và pedal phù hợp trước khi mua.'
      ],
      [
        'Gia đình có không gian vừa phải',
        'Nên kiểm tra kích thước thật và vị trí nguồn điện trước khi lắp đặt.'
      ]
    ],
    experience: [
      'Khi thử piano điện, tập các mẫu âm với tốc độ chậm–nhanh và lực bấm khác nhau để xem khả năng kiểm soát tiếng đàn. Người mới nên ưu tiên sự thoải mái hơn là chỉ lựa chọn theo số lượng hiệu ứng.',
      'Với các bài luyện dài, độ ổn định bàn phím, tiếng nghe và hệ thống pedal ảnh hưởng đến trải nghiệm. Các thông số cụ thể chưa có trong database hiện tại.'
    ],
    explain: [
      [
        'Piano điện',
        'Dùng hệ thống điện tử để tạo và phát âm thanh piano; khác với dây đàn của piano cơ.'
      ],
      ['Cơ chế phím', 'Ảnh hưởng lực bấm và cách luyện kỹ thuật; cần kiểm tra bản công bố của model.'],
      [
        'Âm thanh khi luyện',
        'Nên so sánh qua thiết bị nghe sẽ sử dụng thực tế để tránh khác biệt cảm nhận.'
      ]
    ],
    pros: [
      'Định hướng rõ cho người mới bắt đầu.',
      'Có thể học theo lộ trình nhạc lý và kỹ thuật piano.',
      'Không cần bảo dưỡng lên dây như đàn piano cơ.'
    ],
    cons: [
      'Cần kiểm tra cảm giác phím trước khi mua.',
      'Phụ kiện lắp đặt và pedal có thể là khoản chi thêm.',
      'Thông số số phím, kết nối, công suất chưa được nhập vào hồ sơ sản phẩm.'
    ],
    extras: ['Giá đàn/đế kê phù hợp', 'Ghế piano đúng chiều cao', 'Pedal và tai nghe tương thích']
  },
  7: {
    intro: 'Roland FP-10 là piano điện 88 phím trong danh mục MusicStore, được phân loại hướng đến người chơi trình độ trung cấp. Người dùng có thể cân nhắc mẫu này khi muốn luyện những tác phẩm đòi hỏi sử dụng dải phím rộng.',
    quick: 'Piano điện 88 phím, thuộc phân khúc dành cho người chơi đã có nền tảng theo thông tin cửa hàng.',
    highlights: [
      '88 phím cho phép thực hành các bài phối hợp hai tay trên dải âm rộng.',
      'Phù hợp sử dụng trong lộ trình học và luyện kỹ thuật piano dài hạn.',
      'Thiết kế đàn điện không yêu cầu lên dây cơ học định kỳ.'
    ],
    audience: [
      ['Người học có nền tảng', 'Cần đủ bàn phím để luyện các bài tập và tác phẩm nâng cao dần.'],
      ['Người luyện piano tại nhà', 'Muốn bố trí một góc tập luyện có kiểm soát âm lượng.'],
      ['Giáo viên và học viên', 'Nên so sánh cảm giác phím với tiêu chí chương trình học thực tế.']
    ],
    experience: [
      'Trải nghiệm trên piano điện cần đánh giá độ phản hồi khi chơi legato, staccato, các hợp âm và đoạn nhạc nhanh. Những yếu tố này nên được nghe, thử trực tiếp thay vì dự đoán chỉ từ tên model.',
      'Âm thanh phát ra phụ thuộc bộ tiếng, loa/tai nghe và không gian sử dụng. Khi cân nhắc Roland FP-10, hãy đối chiếu thông số hãng cho công nghệ phím và kết nối.'
    ],
    explain: [
      ['88 phím', 'Cho dải nốt đầy đủ phục vụ nhiều tác phẩm piano.'],
      [
        'Phím nhạy lực',
        'Khả năng thay đổi âm lượng theo lực bấm giúp luyện sắc thái biểu cảm nếu model hỗ trợ.'
      ],
      ['Polyphony', 'Giới hạn số nốt có thể phát đồng thời; số lượng cụ thể của sản phẩm cần xác minh.']
    ],
    pros: [
      'Dải phím phù hợp nhiều bài piano có âm vực rộng.',
      'Có thể đưa vào kế hoạch luyện tập dài hạn.',
      'Không cần bảo dưỡng cơ chế dây piano cơ.'
    ],
    cons: [
      'Cảm giác phím khác piano cơ trong một số tình huống.',
      'Cần kiểm tra điều kiện nguồn điện và phụ kiện.',
      'Database hiện chưa có thông số số tiếng, pedal, kết nối để đối chiếu.'
    ],
    extras: ['Pedal tương thích', 'Giá đàn đủ chắc chắn', 'Ghế piano, tai nghe và khăn phủ']
  },
  8: {
    intro: 'Yamaha PSR-E383 là keyboard 61 phím được định hướng cho người mới bắt đầu. Keyboard phù hợp người thích học hợp âm, giai điệu và khám phá nhiều cách phối đệm, khác với mục tiêu mô phỏng piano acoustic của piano điện.',
    quick: 'Keyboard 61 phím, vỏ nhựa theo dữ liệu cửa hàng, hướng đến học tập nhập môn.',
    highlights: [
      '61 phím cho phép thực hành giai điệu, hợp âm và bài học keyboard phổ thông.',
      'Phù hợp người muốn khám phá cách chơi đệm hát và phối hợp nhịp điệu.',
      'Keyboard có mục tiêu sử dụng khác piano điện; nên chọn theo giáo trình.'
    ],
    audience: [
      ['Người mới học organ/keyboard', 'Muốn học nốt nhạc, tiết tấu và phần đệm cơ bản.'],
      ['Người thích sáng tạo giai điệu', 'Có thể luyện cách phối phần tay trái và tay phải.'],
      ['Người phân vân piano – keyboard', 'Nên xem mục tiêu học để quyết định loại nhạc cụ phù hợp.']
    ],
    experience: [
      'Cảm giác phím của keyboard thường phục vụ chơi linh hoạt các đoạn giai điệu và hợp âm. Nếu mục tiêu là kỹ thuật piano cổ điển, cần cân nhắc khác biệt số phím và cơ chế phím.',
      'Chất âm phụ thuộc bộ tiếng và âm lượng phát thực tế. Dữ liệu cửa hàng không ghi số tiếng nhạc, số điệu đệm hoặc công suất của model nên chưa thể khẳng định các con số này.'
    ],
    explain: [
      ['61 phím', 'Gọn hơn đàn piano 88 phím, đủ cho nhiều bài hát và tiết tấu cơ bản.'],
      [
        'Keyboard',
        'Thường ưu tiên sự đa dụng và phần đệm hơn là mô phỏng hoàn toàn cảm giác của piano cơ.'
      ],
      ['Tính năng đệm', 'Khả năng nhạc cụ hỗ trợ tiết tấu/đệm tự động phải xác minh theo đúng model.']
    ],
    pros: [
      'Dễ tiếp cận các bài keyboard nhập môn.',
      'Số phím phù hợp nhiều bài pop cơ bản.',
      'Thích hợp người muốn tìm hiểu hòa âm và phối đệm.'
    ],
    cons: [
      '61 phím có thể thiếu âm vực với một số bản piano nâng cao.',
      'Cảm giác phím không đồng nhất với đàn piano 88 phím.',
      'Cần kiểm tra chính xác các tính năng và cổng kết nối theo nhà sản xuất.'
    ],
    extras: [
      'Giá đỡ keyboard',
      'Bộ đổi nguồn phù hợp (nếu không có sẵn)',
      'Tai nghe và bao đàn đúng kích thước'
    ]
  },
  9: {
    intro: 'Casio CT-S300 là keyboard di động dành cho người mới theo thông tin MusicStore. Mẫu đàn phù hợp nhu cầu học nhạc cơ bản và thực hành giai điệu ở không gian linh hoạt.',
    quick: 'Keyboard di động 61 phím, phân loại người mới bắt đầu; chất liệu nhựa.',
    highlights: [
      'Hệ 61 phím cho các bài luyện giai điệu và hợp âm cơ bản.',
      'Định hướng di động, thích hợp người muốn sắp xếp góc luyện tập linh hoạt.',
      'Phù hợp khám phá nhạc lý trước khi quyết định nâng cấp.'
    ],
    audience: [
      ['Học sinh mới học keyboard', 'Cần luyện nốt nhạc, nhịp và tiết tấu theo lộ trình.'],
      ['Người thích luyện tập linh hoạt', 'Muốn dễ bố trí đàn trên giá hoặc bàn phù hợp.'],
      ['Người mua đàn cho gia đình', 'Nên thử kích thước phím và kiểm tra phụ kiện nguồn.']
    ],
    experience: [
      'Đối với keyboard di động, sự thoải mái khi bấm và khả năng quan sát bảng điều khiển là yếu tố quan trọng. Nên thử các bài nhạc có cả phần hợp âm lẫn giai điệu.',
      'Âm thanh khi biểu diễn phụ thuộc thiết bị phát và chế độ đang chọn. Danh sách tiếng nhạc và chế độ điệu đệm cụ thể cần đối chiếu tài liệu chính thức.'
    ],
    explain: [
      ['61 phím', 'Phù hợp phần lớn bài học keyboard nhập môn nhưng không phải dải 88 phím của piano.'],
      [
        'Khả năng di động',
        'Khi mang đi thường xuyên, cần quan tâm trọng lượng, nguồn điện và túi bảo vệ.'
      ],
      [
        'Tính năng âm sắc',
        'Các loại tiếng/nhịp nếu có giúp thử phong cách, nhưng không nên chọn đàn chỉ dựa vào số lượng hiệu ứng.'
      ],
      ['Nguồn điện', 'Cần đối chiếu chuẩn bộ đổi nguồn hoặc khả năng dùng pin trên đúng phiên bản.']
    ],
    pros: [
      'Phù hợp tiếp cận keyboard từ căn bản.',
      'Có thể bố trí trong nhiều không gian sinh hoạt.',
      'Đáp ứng nhu cầu làm quen phối hợp hai tay.'
    ],
    cons: [
      'Không thay thế hoàn toàn đàn piano 88 phím trong giáo trình chuyên sâu.',
      'Cần kiểm tra cổng kết nối và nguồn tương thích.',
      'Tính năng chi tiết chưa được cập nhật đầy đủ vào database.'
    ],
    extras: ['Giá đàn keyboard', 'Túi đựng có đệm chống va chạm', 'Tai nghe và bộ nguồn đúng tiêu chuẩn']
  },
  10: {
    intro: 'Roland TD-02K là bộ trống điện được MusicStore định hướng cho người mới luyện tập. Khác với trống acoustic, loại nhạc cụ này tạo tiếng bằng hệ thống điện tử và cần kiểm tra bộ nghe phù hợp khi sử dụng.',
    quick: 'Bộ trống điện; chất liệu nhựa và kim loại theo dữ liệu cửa hàng; phù hợp người mới bắt đầu.',
    highlights: [
      'Dạng trống điện dành cho luyện nhịp và phối hợp chân–tay.',
      'Có thể kiểm soát cách phát tiếng thông qua thiết bị điện tử phù hợp.',
      'Thích hợp tập các bài nhịp căn bản trước khi mở rộng kỹ thuật.'
    ],
    audience: [
      ['Người mới học trống', 'Luyện giữ nhịp, đọc tiết tấu và phối hợp tay chân.'],
      ['Người luyện ở nhà', 'Muốn chủ động kiểm soát âm lượng so với trống acoustic.'],
      ['Học viên trống hiện đại', 'Cần kiểm tra cấu hình các pad, pedal và module trước khi chọn.']
    ],
    experience: [
      'Cảm giác gõ trên pad trống điện khác mặt trống acoustic. Độ nảy, phản hồi lực và độ ổn định bộ khung ảnh hưởng đáng kể đến bài tập.',
      'Âm sắc được phát thông qua module và thiết bị nghe. Tiếng va chạm cơ học của dùi/pedal vẫn có thể tồn tại dù giảm âm lượng phát điện tử.'
    ],
    explain: [
      ['Pad trống', 'Bề mặt nhận cú gõ để tạo tín hiệu, thay thế nhiều vị trí mặt trống acoustic.'],
      ['Module âm thanh', 'Thiết bị nhận tín hiệu và phát mẫu tiếng trống, cần xem thông số đúng model.'],
      ['Độ ổn định khung', 'Ảnh hưởng vị trí pad và cảm giác tập khi đánh mạnh/yếu.']
    ],
    pros: [
      'Hữu ích luyện tiết tấu và kiểm soát lực gõ.',
      'Phù hợp người muốn giảm mức tiếng phát ra qua hệ thống âm thanh.',
      'Có thể đưa vào lộ trình học trống cơ bản.'
    ],
    cons: [
      'Cảm giác pad và trống thật không hoàn toàn giống nhau.',
      'Cần có nguồn điện và thiết bị nghe tương thích.',
      'Không thể khẳng định hoàn toàn không gây tiếng ồn do vẫn có va chạm cơ học.'
    ],
    extras: [
      'Dùi trống phù hợp pad',
      'Ghế trống và thảm chống trượt',
      'Tai nghe hoặc loa phù hợp cổng âm thanh'
    ]
  },
  11: {
    intro: 'Pearl Roadshow là bộ trống acoustic dùng mặt trống và thân trống tạo âm thanh cơ học. Sản phẩm được MusicStore phân loại cho người đã có nền tảng nhất định và muốn luyện hoặc biểu diễn với cảm giác trống thật.',
    quick: 'Bộ trống acoustic; vật liệu gỗ, kim loại; người chơi trình độ trung cấp theo dữ liệu cửa hàng.',
    highlights: [
      'Phát âm thanh trực tiếp qua mặt và thân trống, không phụ thuộc bộ xử lý tiếng.',
      'Phù hợp luyện kiểm soát lực gõ, tiết tấu và phối hợp từng bộ phận.',
      'Cảm nhận được cộng hưởng và độ vang trực tiếp của bộ trống acoustic.'
    ],
    audience: [
      ['Người đã học nhịp cơ bản', 'Muốn phát triển kỹ thuật chơi trống acoustic thực tế.'],
      ['Người luyện cùng ban nhạc', 'Cần trải nghiệm độ phản hồi và âm lượng tự nhiên.'],
      ['Người có không gian phù hợp', 'Cần tính đến tiếng ồn, diện tích bộ trống và khả năng tiêu âm.']
    ],
    experience: [
      'Trống acoustic có phản hồi lực đánh trực tiếp từ mặt trống, cymbal và cơ cấu pedal. Chất âm phụ thuộc cách lên dây mặt trống, vật liệu, không gian và cách dùng dùi.',
      'Hãy kiểm tra chi tiết số lượng trống, chân đế và cymbal trong gói bán thực tế; tên bộ sản phẩm không xác nhận đầy đủ những hạng mục này trong database.'
    ],
    explain: [
      ['Mặt trống', 'Bộ phận rung khi gõ; độ căng ảnh hưởng cao độ và cảm giác nảy.'],
      ['Thân trống', 'Góp phần vào cộng hưởng và chất âm cơ học.'],
      ['Hardware', 'Các chân đế, giá đỡ, pedal; cần xác minh danh mục cung cấp trong bộ bán.']
    ],
    pros: [
      'Cảm giác đánh trực tiếp, không cần module điện tử để phát tiếng.',
      'Phù hợp rèn kỹ thuật trống acoustic và chơi cùng ban nhạc.',
      'Có thể điều chỉnh âm sắc bằng cách thay/lên dây mặt trống.'
    ],
    cons: [
      'Âm lượng lớn, cần cân nhắc không gian và tiếng ồn.',
      'Chiếm diện tích hơn nhiều loại bộ trống điện gọn.',
      'Các bộ phận cần vệ sinh, chỉnh căng và bảo quản định kỳ.'
    ],
    extras: [
      'Dùi trống, bao dùi và miếng tập',
      'Ghế trống, thảm chống trượt',
      'Phụ kiện giảm âm, dụng cụ chỉnh mặt trống'
    ]
  },
  12: {
    intro: 'Yamaha V5SC 4/4 là violin kích cỡ 4/4 được cửa hàng định hướng cho người mới. Violin đòi hỏi kỹ thuật phối hợp giữa tay giữ nốt, tay kéo vĩ và khả năng nghe cao độ ngay từ giai đoạn nhập môn.',
    quick: 'Violin cỡ 4/4; chất liệu gỗ; phân loại phù hợp người mới bắt đầu.',
    highlights: [
      'Cỡ 4/4 phù hợp để cân nhắc cho người chơi có sải tay phù hợp.',
      'Violin là nhạc cụ dây kéo, chú trọng phát triển tai nghe và cao độ.',
      'Có thể dùng luyện gam, bài tập vĩ và các bản nhạc đơn giản.'
    ],
    audience: [
      ['Người bắt đầu học violin', 'Cần bài tập tư thế, kéo vĩ và ngón tay đúng.'],
      [
        'Người có sải tay phù hợp cỡ 4/4',
        'Nên thử trực tiếp cùng giáo viên để xác định kích cỡ phù hợp.'
      ],
      ['Người muốn chơi giai điệu cổ điển', 'Cần kiên nhẫn rèn độ chính xác của cao độ.']
    ],
    experience: [
      'Âm thanh violin phát ra khi lông vĩ ma sát với dây; góc kéo, tốc độ và lực tay ảnh hưởng rõ tới độ mượt hay gắt của tiếng.',
      'Với người mới, giai đoạn đầu có thể phát tiếng chưa ổn định. Cỡ đàn và độ thoải mái khi đặt vai/cằm quan trọng không kém chất liệu.'
    ],
    explain: [
      ['Cỡ 4/4', 'Ký hiệu kích cỡ violin; cần chọn theo chiều dài tay và tư thế người chơi.'],
      ['Vĩ đàn', 'Dùng kéo trên dây tạo dao động, cần vệ sinh và sử dụng nhựa thông đúng cách.'],
      ['Lên dây', 'Violin nhạy với thay đổi độ căng; nên học cách lên dây an toàn.']
    ],
    pros: [
      'Phù hợp luyện tai nghe, cao độ và kỹ thuật kéo vĩ.',
      'Cỡ 4/4 là một lựa chọn phổ biến cho người chơi đủ sải tay.',
      'Nhạc cụ mộc không cần bộ phát âm thanh điện tử.'
    ],
    cons: [
      'Đường học violin cần thời gian để phát tiếng sạch và đúng cao độ.',
      'Sai kích cỡ có thể làm tư thế không thoải mái.',
      'Cần kiểm tra bộ phụ kiện đi kèm thay vì mặc định có sẵn vĩ, hộp và nhựa thông.'
    ],
    extras: ['Hộp đàn đúng cỡ 4/4', 'Vĩ đàn và nhựa thông', 'Gối kê vai, máy lên dây và khăn lau']
  },
  13: {
    intro: 'Suzuki NS-20 là violin học tập bằng gỗ theo mô tả MusicStore. Đây là lựa chọn để người học khám phá kỹ thuật dây kéo, luyện nghe cao độ và chơi các giai điệu từ đơn giản đến phức tạp hơn.',
    quick: 'Violin học tập; chất liệu gỗ; định hướng người mới. Cần xác minh kích cỡ trước khi mua.',
    highlights: [
      'Phù hợp chủ đề luyện violin căn bản theo phân loại cửa hàng.',
      'Giúp phát triển kỹ thuật kéo vĩ, đổi dây và nghe cao độ.',
      'Là nhạc cụ dây kéo sử dụng âm thanh mộc.'
    ],
    audience: [
      ['Người mới học violin', 'Cần có giáo trình hoặc người hướng dẫn trong giai đoạn làm quen.'],
      ['Phụ huynh mua cho học sinh', 'Phải xác định cỡ đàn và độ dài tay phù hợp.'],
      ['Người tập độc tấu giai điệu', 'Muốn phát triển khả năng tạo tiếng và biểu cảm bằng vĩ.']
    ],
    experience: [
      'Chất âm violin phụ thuộc tư thế, lực và tốc độ kéo vĩ, tình trạng dây cũng như không gian âm học. Khả năng phát tiếng ổn định của người chơi quyết định lớn đến trải nghiệm thực tế.',
      'Nên kiểm tra độ căng dây, ngựa đàn, cơ cấu chỉnh dây và cảm giác cầm vĩ trong buổi thử sản phẩm.'
    ],
    explain: [
      ['Kích cỡ đàn', 'Quyết định tư thế ôm và khả năng với tay; cần xác minh giá trị đúng model.'],
      ['Ngựa đàn', 'Bộ phận truyền rung từ dây đến thân đàn, cần được đặt đúng.'],
      [
        'Nhựa thông',
        'Dùng cho lông vĩ tạo độ bám với dây, không phải phụ kiện có thể bỏ qua nếu chơi bằng vĩ.'
      ]
    ],
    pros: [
      'Nội dung học tập phù hợp mục tiêu violin nhập môn.',
      'Rèn luyện tai nghe và kiểm soát cao độ.',
      'Không yêu cầu hệ thống ampli để phát tiếng.'
    ],
    cons: [
      'Không có phím đàn cố định nên giữ cao độ khó với người mới.',
      'Yêu cầu chọn đúng cỡ và chăm sóc đàn cẩn thận.',
      'Database chưa có kích cỡ và chi tiết gói phụ kiện cần xác minh.'
    ],
    extras: [
      'Vĩ đàn và nhựa thông phù hợp',
      'Hộp đàn và gối kê vai đúng cỡ',
      'Máy lên dây, khăn lau chuyên dụng'
    ]
  },
  14: {
    intro: 'Kala KA-15S là ukulele soprano bốn dây, được MusicStore ghi nhận chất liệu gỗ mahogany. Dòng đàn này phù hợp người thích nhạc cụ có dáng nhỏ, học hợp âm nhanh và đệm hát nhẹ nhàng.',
    quick: 'Ukulele soprano 4 dây, gỗ mahogany, dành cho người mới bắt đầu.',
    highlights: [
      'Dáng soprano nhỏ gọn, thuận tiện cho người muốn mang đàn đi học hoặc đi chơi.',
      'Bốn dây giúp tiếp cận nhiều hợp âm ukulele thông dụng.',
      'Phong cách ukulele phù hợp những bài hát vui, nhịp đệm đơn giản.'
    ],
    audience: [
      ['Người chưa từng học nhạc cụ dây', 'Có thể bắt đầu bằng các hợp âm cơ bản và tiết tấu chậm.'],
      ['Người thích hát và đệm đàn', 'Dễ kết hợp giai điệu hát cùng nhịp quạt chả.'],
      ['Người ưu tiên kích thước nhỏ', 'Nên thử khoảng cách phím đàn và sự vừa tay.']
    ],
    experience: [
      'Ukulele soprano thường tạo âm sắc tươi, gọn, phản hồi nhanh khi gảy. Dáng đàn nhỏ có thể khiến khoảng cách các phím ngắn hơn những cỡ ukulele lớn.',
      'Chất âm thực tế phụ thuộc dây, cách gảy, lên dây và cấu tạo từng cây. Nên thử cả hợp âm lẫn gảy từng nốt.'
    ],
    explain: [
      ['Soprano', 'Kích cỡ nhỏ truyền thống của ukulele, phù hợp người thích đàn gọn.'],
      ['Bốn dây', 'Giúp thao tác nhiều hợp âm đơn giản; cách lên dây khác guitar sáu dây.'],
      ['Mahogany', 'Tên nhóm gỗ được cửa hàng ghi nhận; chất âm còn phụ thuộc cấu tạo và dây đàn.']
    ],
    pros: [
      'Kích thước gọn và dễ mang theo.',
      'Dễ tiếp cận nhịp đệm ukulele cơ bản.',
      'Phù hợp chơi thư giãn và đệm hát.'
    ],
    cons: [
      'Không gian giữa phím đàn có thể hơi chật với người bàn tay lớn.',
      'Âm vực và độ đầy âm khác guitar.',
      'Cần chọn dây và cách lên dây đúng cho ukulele soprano.'
    ],
    extras: ['Bao ukulele soprano', 'Máy lên dây có chế độ ukulele', 'Dây thay thế và giá treo/đỡ đàn']
  },
  15: {
    intro: 'Kala KA-C là ukulele concert bốn dây với vật liệu gỗ mahogany được ghi trong database. Dáng concert là lựa chọn đáng cân nhắc nếu người dùng muốn một cây ukulele có kích thước lớn hơn soprano và không gian bấm phím thoải mái hơn.',
    quick: 'Ukulele concert 4 dây, gỗ mahogany, định hướng người mới bắt đầu.',
    highlights: [
      'Dáng concert thường có kích thước lớn hơn soprano, hữu ích khi so sánh độ vừa tay.',
      'Bốn dây phù hợp luyện các hợp âm và đoạn giai điệu ukulele.',
      'Phù hợp vừa đệm hát vừa luyện nhấn từng nốt.'
    ],
    audience: [
      ['Người mới học ukulele', 'Muốn bắt đầu bằng hợp âm, nhịp điệu và giai điệu ngắn.'],
      ['Người thấy soprano hơi nhỏ', 'Có thể thử cỡ concert để đánh giá tư thế và khoảng cách phím.'],
      ['Người thích đệm hát nhẹ', 'Nhạc cụ thích hợp cho những buổi chơi nhạc nhóm nhỏ.']
    ],
    experience: [
      'Concert ukulele thường mang đến cảm giác cầm khác soprano nhờ kích thước dài hơn. Điều này có thể tạo khác biệt về khoảng cách tay bấm và phản hồi khi gảy.',
      'Hãy thử gảy hợp âm nhẹ, chơi các nốt ở ngăn cao và kiểm tra dây có bị rè. Chất âm cụ thể phụ thuộc thiết lập đàn và dây.'
    ],
    explain: [
      ['Concert', 'Kích thước ukulele nằm giữa soprano và tenor trong phân loại phổ biến.'],
      ['Bốn dây', 'Phù hợp cách học hợp âm ukulele, không dùng chung cách lên dây với guitar.'],
      ['Khoảng cách phím', 'Ảnh hưởng độ thoải mái của bàn tay khi học các thế bấm.']
    ],
    pros: [
      'Đáng cân nhắc khi cần cỡ đàn lớn hơn soprano.',
      'Phù hợp luyện đệm và giai điệu.',
      'Dễ kết hợp các bài hát ukulele phổ biến.'
    ],
    cons: [
      'Không nhỏ gọn bằng ukulele soprano.',
      'Cần thử để xác định kích thước có thực sự phù hợp.',
      'Tình trạng dây và setup có thể ảnh hưởng âm thanh.'
    ],
    extras: ['Bao ukulele concert đúng cỡ', 'Máy lên dây và bộ dây dành cho concert', 'Giá đỡ, khăn lau đàn']
  },
  16: {
    intro: 'Yamaha YRS-24B là sáo recorder học sinh bằng nhựa ABS theo dữ liệu cửa hàng. Nhạc cụ này phù hợp những bài học nhận biết nốt nhạc, hơi thở và giai điệu đơn giản ở giai đoạn nhập môn.',
    quick: 'Sáo recorder bằng nhựa ABS; hướng đến người mới bắt đầu và học sinh.',
    highlights: [
      'Chơi bằng hơi thở, giúp luyện kiểm soát luồng hơi và tiết tấu.',
      'Vật liệu nhựa ABS phù hợp mục tiêu bảo quản và vệ sinh theo hướng dẫn.',
      'Có thể bắt đầu từ các bản nhạc thiếu nhi và giai điệu nhập môn.'
    ],
    audience: [
      ['Học sinh học âm nhạc', 'Luyện đọc nốt và cách đặt ngón theo các bài học recorder.'],
      ['Người mới học nhạc cụ hơi', 'Rèn cách lấy hơi, nhả hơi và giữ trường độ.'],
      ['Người muốn nhạc cụ gọn nhẹ', 'Có thể cân nhắc khi ưu tiên không gian cất giữ nhỏ.']
    ],
    experience: [
      'Recorder phát tiếng bằng luồng hơi đi qua khe thổi, nên độ mạnh và ổn định của hơi tác động trực tiếp tới cao độ và chất lượng âm.',
      'Người mới cần tập hơi nhẹ, rõ và bịt lỗ kín. Không nên thổi quá mạnh để cố tăng âm lượng vì có thể làm tiếng bị chói hoặc sai cao độ.'
    ],
    explain: [
      ['Nhựa ABS', 'Vật liệu nhựa thường dùng ở recorder học tập, thuận tiện vệ sinh đúng cách.'],
      ['Kiểm soát hơi', 'Giúp giữ âm đều và chuyển nốt rõ ràng; là yếu tố kỹ thuật quan trọng.'],
      [
        'Hệ ngón',
        'Cách đặt ngón cần theo sơ đồ hướng dẫn của đúng model, không nên đoán theo hình thức bên ngoài.'
      ]
    ],
    pros: [
      'Phù hợp bài học nhận biết nốt và tiết tấu.',
      'Kích thước nhạc cụ nhỏ, tiện bảo quản.',
      'Giúp phát triển kỹ năng hơi và nghe cao độ.'
    ],
    cons: [
      'Người mới dễ phát tiếng chói khi thổi sai lực.',
      'Cần vệ sinh sau khi sử dụng và không dùng chung thiếu vệ sinh.',
      'Cần kiểm tra hệ ngón và hướng dẫn chuẩn của model.'
    ],
    extras: ['Túi/hộp cất sáo', 'Que lau và khăn mềm phù hợp', 'Sách hoặc sơ đồ thế bấm recorder']
  },
  17: {
    intro: 'Suzuki Folkmaster là harmonica 10 lỗ theo mô tả MusicStore. Đây là nhạc cụ hơi nhỏ gọn, thích hợp người muốn khám phá cách thổi và hút hơi tạo giai điệu trong các bài hát đơn giản.',
    quick: 'Harmonica 10 lỗ, chất liệu kim loại theo dữ liệu cửa hàng; hướng đến người mới.',
    highlights: [
      'Cấu trúc 10 lỗ giúp làm quen cách định vị âm bằng miệng.',
      'Nhỏ gọn, tiện dùng để học các đoạn giai điệu ngắn.',
      'Học harmonica giúp rèn điều khiển hơi và cảm nhận nhịp.'
    ],
    audience: [
      ['Người mới học harmonica', 'Muốn luyện thổi từng nốt và các mẫu câu ngắn.'],
      ['Người cần nhạc cụ di động', 'Quan tâm đến một nhạc cụ nhỏ dễ cất giữ.'],
      ['Người yêu nhạc folk, blues', 'Có thể học những kỹ thuật đặc trưng theo đúng loại harmonica.']
    ],
    experience: [
      'Harmonica tạo tiếng từ luồng hơi khiến lưỡi gà rung; thổi và hút thường tạo ra các nốt khác nhau. Người học nên luyện hơi đều, tránh dùng quá nhiều sức.',
      'Chất âm phụ thuộc tư thế môi, cách lấy hơi và loại kèn. Đặc biệt phải xác minh giọng (key) của sản phẩm trước khi chọn tài liệu học.'
    ],
    explain: [
      ['10 lỗ', 'Là số vị trí thổi/hút, không đồng nghĩa với chỉ có 10 nốt nhạc.'],
      [
        'Giọng kèn (key)',
        'Quyết định cao độ tương ứng trong hệ nốt; cần kiểm tra đúng biến thể trước khi mua.'
      ],
      ['Hơi thổi/hút', 'Hai cách tạo tiếng phổ biến, nên luyện luân phiên để tránh căng hơi.'],
      ['Lưỡi gà', 'Bộ phận kim loại rung trong luồng hơi để tạo ra âm thanh harmonica.']
    ],
    pros: [
      'Kích thước nhỏ, dễ mang theo.',
      'Phù hợp luyện hơi, giai điệu ngắn và nhịp điệu.',
      'Không cần ampli trong nhu cầu chơi mộc thông thường.'
    ],
    cons: [
      'Độ chính xác từng nốt cần luyện kỹ thuật khẩu hình.',
      'Không thể suy ra key của kèn chỉ từ tên đang lưu trong database.',
      'Cần giữ vệ sinh miệng và bảo quản kèn phù hợp.'
    ],
    extras: [
      'Hộp bảo vệ kèn',
      'Khăn lau khô, dụng cụ vệ sinh đúng hướng dẫn',
      'Giáo trình dành cho harmonica 10 lỗ đúng giọng'
    ]
  },
  18: {
    intro: 'Đàn tranh 17 dây là nhạc cụ truyền thống Việt Nam, dùng kỹ thuật gảy và nhấn dây để tạo giai điệu. Dữ liệu MusicStore ghi vật liệu gỗ và định hướng cho người chơi có nền tảng trung cấp.',
    quick: 'Đàn tranh truyền thống 17 dây, chất liệu gỗ, xuất xứ Việt Nam theo dữ liệu cửa hàng.',
    highlights: [
      'Cấu trúc 17 dây phù hợp tìm hiểu âm nhạc truyền thống và cách gảy đặc trưng.',
      'Chơi nhạc dựa trên phối hợp gảy, nhấn, rung và kiểm soát độ ngân.',
      'Mang âm sắc mộc giàu tính biểu cảm của nhạc cụ dân tộc.'
    ],
    audience: [
      ['Người học nhạc dân tộc', 'Muốn đi sâu vào kỹ thuật đàn tranh và các làn điệu truyền thống.'],
      ['Người đã có cơ sở nhạc lý', 'Có thể tiếp cận các bài cần phối hợp hai tay phức tạp.'],
      [
        'Người yêu âm sắc truyền thống',
        'Quan tâm khả năng diễn tả sắc thái và độ ngân bằng kỹ thuật tay.'
      ]
    ],
    experience: [
      'Đàn tranh được gảy để làm dây rung; tay còn lại có thể nhấn hoặc rung dây nhằm thay đổi sắc thái và cao độ. Cảm giác chơi khác đàn guitar do vị trí dây và kỹ thuật tạo tiếng.',
      'Nên kiểm tra độ ổn định của cầu đàn, độ căng dây và bề mặt đàn trước khi chọn. Âm sắc phụ thuộc kỹ thuật gảy, chất liệu và cách lên dây.'
    ],
    explain: [
      ['17 dây', 'Số dây của mẫu được bán, quyết định cách bố trí các dây và bài luyện tương ứng.'],
      ['Cầu đàn', 'Định vị dây và ảnh hưởng cao độ, cần được chỉnh đúng.'],
      ['Nhấn/rung', 'Kỹ thuật tạo thay đổi cao độ và sắc thái sau khi gảy dây.']
    ],
    pros: [
      'Thể hiện đặc trưng âm nhạc truyền thống Việt Nam.',
      'Có nhiều khả năng biểu cảm bằng kỹ thuật tay.',
      'Phù hợp học tập và biểu diễn nhạc dân tộc.'
    ],
    cons: [
      'Cần có hướng dẫn kỹ thuật và phương pháp lên dây phù hợp.',
      'Cần không gian đặt đàn và vận chuyển an toàn.',
      'Chi tiết cấu tạo, kích thước và bộ phụ kiện chưa được cập nhật trong database.'
    ],
    extras: [
      'Móng gảy và băng quấn phù hợp',
      'Bao/hộp đàn tranh đúng kích thước',
      'Dụng cụ lên dây và khăn lau đàn'
    ]
  },
  19: {
    intro: 'D’Addario EJ16 là bộ dây dành cho guitar acoustic, không phải một cây đàn hoàn chỉnh. Với phụ kiện này, người mua nên ưu tiên kiểm tra đúng loại guitar, quy cách bộ dây và thông số cỡ dây trước khi thay.',
    quick: 'Dây guitar acoustic, chất liệu kim loại theo dữ liệu cửa hàng; phụ kiện thay thế và bảo dưỡng.',
    highlights: [
      'Dùng trong nhu cầu thay bộ dây acoustic sau thời gian sử dụng.',
      'Chất liệu kim loại theo thông tin cửa hàng.',
      'Việc thay dây đúng chuẩn giúp duy trì khả năng lên dây và cảm giác chơi ổn định.'
    ],
    audience: [
      [
        'Người đang có guitar acoustic',
        'Cần một bộ dây thay thế khi dây cũ bị gỉ, đứt hoặc xuống tiếng.'
      ],
      ['Người bảo dưỡng đàn', 'Muốn chủ động chuẩn bị phụ kiện định kỳ.'],
      [
        'Người cân nhắc độ căng dây',
        'Cần kiểm tra thông số gauge và chất liệu chính xác trên bao bì sản phẩm.'
      ]
    ],
    experience: [
      'Dây mới có thể tạo cảm giác bấm và âm sắc khác so với dây đã dùng lâu ngày. Kết quả phụ thuộc cỡ dây, thiết lập đàn và kỹ thuật gảy.',
      'Vì đây là phụ kiện, nó không tự tạo âm thanh độc lập. Phần cảm giác chơi và tiếng đàn được đánh giá sau khi lắp lên một cây guitar tương thích.'
    ],
    explain: [
      [
        'Gauge',
        'Cỡ đường kính dây, có thể ảnh hưởng lực bấm và độ căng; cần xem số đo trên bộ sản phẩm thật.'
      ],
      [
        'Guitar acoustic',
        'Bộ dây cần tương thích kiểu đàn; không mặc nhiên dùng cho guitar classic dây nylon.'
      ],
      ['Thay dây', 'Nên thay đúng kỹ thuật, giữ độ căng hợp lý và kiểm tra đàn sau khi lắp.']
    ],
    pros: [
      'Phù hợp nhu cầu bảo dưỡng guitar acoustic.',
      'Cho phép làm mới cảm giác và tiếng đàn khi dây cũ đã xuống chất lượng.',
      'Có thể dự phòng trong hộp phụ kiện người chơi.'
    ],
    cons: [
      'Không dùng sai loại đàn hoặc sai mức độ căng khuyến nghị.',
      'Cỡ dây chi tiết chưa được ghi ở database hiện tại.',
      'Việc thay dây không đúng kỹ thuật có thể ảnh hưởng khả năng lên dây hoặc đàn.'
    ],
    extras: ['Máy lên dây guitar', 'Dụng cụ cắt dây và quay khóa', 'Khăn lau cần đàn, khăn lau dây']
  },
  20: {
    intro: 'Yamaha THR10II là ampli guitar nhỏ gọn theo mô tả MusicStore. Đây là thiết bị khuếch đại/phát tiếng cho guitar, giúp người chơi nghe và điều chỉnh âm thanh khi luyện tập hoặc thử các cách xử lý tiếng.',
    quick: 'Ampli guitar nhỏ gọn; chất liệu kim loại theo dữ liệu cửa hàng; định hướng người dùng có nền tảng trung cấp.',
    highlights: [
      'Thiết bị hỗ trợ phát tiếng guitar qua hệ thống khuếch đại.',
      'Phù hợp khám phá âm sắc khi luyện guitar điện với thiết bị tương thích.',
      'Kích thước được mô tả nhỏ gọn, nên kiểm tra kích thước thật trước khi bố trí.'
    ],
    audience: [
      ['Người chơi guitar điện', 'Cần ampli để nghe tiếng đàn và thử cách điều chỉnh âm sắc.'],
      ['Người luyện đàn tại nhà', 'Muốn bố trí thiết bị phát âm thanh trong một góc luyện tập.'],
      [
        'Người thích so sánh chất tiếng',
        'Có thể thử các thiết lập khác nhau cùng cây guitar đang sử dụng.'
      ]
    ],
    experience: [
      'Ampli tác động trực tiếp đến chất tiếng nghe được: mức âm lượng, cấu hình âm sắc và các thiết lập xử lý làm khác biệt kết quả dù cùng một cây đàn.',
      'Khi thử, nên nghe ở mức âm lượng vừa phải và kiểm tra độ sạch tiếng khi gảy nhẹ, mạnh. Công suất, số kênh và cổng kết nối chi tiết chưa có trong database nên cần xác minh trước khi mua.'
    ],
    explain: [
      ['Ampli guitar', 'Thiết bị nhận và khuếch đại tín hiệu nhạc cụ để phát tiếng.'],
      ['EQ', 'Bộ điều chỉnh cân bằng các dải âm, giúp phù hợp phòng nghe và cách chơi.'],
      [
        'Gain',
        'Mức khuếch đại đầu vào, có thể ảnh hưởng độ méo tiếng nếu thiết bị có điều khiển tương ứng.'
      ]
    ],
    pros: [
      'Hữu ích trong bộ thiết bị luyện guitar điện.',
      'Có thể điều chỉnh cảm nhận âm sắc theo môi trường nghe.',
      'Mô tả sản phẩm định hướng kiểu dáng nhỏ gọn.'
    ],
    cons: [
      'Cần nguồn điện và cáp nhạc cụ tương thích.',
      'Không có ý nghĩa như một nhạc cụ độc lập nếu chưa kết nối tín hiệu phù hợp.',
      'Thông số công suất và đầu ra chưa được xác nhận bằng dữ liệu cửa hàng.'
    ],
    extras: [
      'Cáp nhạc cụ chất lượng',
      'Tai nghe hoặc thiết bị thu âm tương thích nếu ampli hỗ trợ',
      'Túi bảo vệ hoặc khăn phủ chống bụi'
    ]
  }
};

// Ngăn ghép nhầm nội dung nếu Admin thay sản phẩm nhưng dùng lại cùng ID.
const ORIGINAL_SLUGS = {
  1: "guitar-yamaha-f310",
  2: "guitar-fender-fa125",
  3: "guitar-ibanez-grx70qa",
  4: "guitar-cordoba-c1m",
  5: "piano-yamaha-p145",
  6: "piano-casio-cdps110",
  7: "piano-roland-fp10",
  8: "keyboard-yamaha-psre383",
  9: "keyboard-casio-cts300",
  10: "trong-roland-td02k",
  11: "trong-pearl-roadshow",
  12: "violin-yamaha-v5sc",
  13: "violin-suzuki-ns20",
  14: "ukulele-kala-ka15s",
  15: "ukulele-kala-kac",
  16: "sao-yamaha-yrs24b",
  17: "harmonica-suzuki",
  18: "dan-tranh-17-day",
  19: "day-guitar-ej16",
  20: "ampli-yamaha-thr10ii"
};
export function editorialForProduct(product) {
  const expanded = expandedProductFor(product);
  if (expanded) return expanded.editorial;
  const key = Number(product?.id);
  const entry = !product?.slug || product.slug === ORIGINAL_SLUGS[key] ? ARTICLES[key] : null;
  if (entry) return entry;
  // Với sản phẩm mới bổ sung sau này: bài viết an toàn, không dựng thông số chưa có.
  const name = product?.name || 'nhạc cụ này';
  return {
    intro: `${name} hiện có tại MusicStore. Bạn có thể tham khảo mô tả, thuộc tính, biến thể và tình trạng sản phẩm do cửa hàng cung cấp; những chi tiết chưa được cập nhật nên được xác nhận trước khi đặt mua.`,
    quick: product?.description || 'Thông tin kỹ thuật đang được cập nhật từ dữ liệu cửa hàng.',
    highlights: [
      product?.description || `Tìm hiểu ưu điểm chính của ${name}.`,
      'Có thể chọn biến thể và kiểm tra giá, tồn kho hiện tại.',
      'Xem thông tin chất liệu, xuất xứ và trình độ phù hợp ở phần thông số.'
    ],
    audience: [
      ['Người quan tâm loại nhạc cụ này', 'Hãy đối chiếu mục đích chơi, trình độ và ngân sách.'],
      ['Người chuẩn bị học tập', 'Nên hỏi thêm về giáo trình, cảm giác chơi và phụ kiện cần có.']
    ],
    experience: [
      'Trải nghiệm thực tế phụ thuộc cấu tạo, điều kiện sử dụng và kỹ thuật của người chơi.',
      'Hãy nghe thử trực tiếp hoặc trao đổi với nhân viên để xác minh những đặc điểm chưa được ghi trong hồ sơ sản phẩm.'
    ],
    explain: [
      ['Thông số kỹ thuật', 'Các chỉ số và thuộc tính giúp so sánh giữa những sản phẩm cùng loại.'],
      ['Biến thể', 'Mỗi phiên bản có thể có màu, giá bán và tồn kho riêng.']
    ],
    pros: [
      'Có thể tham khảo dữ liệu sản phẩm cập nhật từ hệ thống.',
      'Cho phép so sánh các biến thể đang được kinh doanh.'
    ],
    cons: [
      'Chưa có tài liệu kỹ thuật đầy đủ trong cơ sở dữ liệu.',
      'Các phụ kiện đi kèm cần được cửa hàng xác nhận riêng.'
    ],
    extras: [
      'Bao/hộp bảo vệ phù hợp',
      'Dụng cụ bảo dưỡng tương thích',
      'Phụ kiện học tập theo gợi ý nhân viên'
    ]
  };
}
export const PRODUCT_EDITORIAL_COUNT = Object.keys(ARTICLES).length + Object.keys(EXPANDED_PRODUCTS).length;
