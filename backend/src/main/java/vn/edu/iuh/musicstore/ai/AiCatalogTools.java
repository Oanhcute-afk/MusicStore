package vn.edu.iuh.musicstore.ai;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;
import vn.edu.iuh.musicstore.service.CatalogService;
import vn.edu.iuh.musicstore.service.TrendService;
import vn.edu.iuh.musicstore.service.OrderService;
import vn.edu.iuh.musicstore.service.CurrentUser;
import java.math.BigDecimal;
import java.util.*;

@Component
public class AiCatalogTools {
    private final CatalogService catalog;
    private final TrendService trends;
    private final SemanticCatalogService semantic;
    private final OrderService orders;
    private final CurrentUser current;
    public AiCatalogTools(CatalogService catalog, TrendService trends, SemanticCatalogService semantic, OrderService orders,
        CurrentUser current) {
        this.catalog = catalog;
        this.trends = trends;
        this.semantic = semantic;
        this.orders = orders;
        this.current = current;
    }

    @Tool(description = "Tìm nhạc cụ đang bán theo tên hoặc từ khóa. budgetVnd = 0 nếu không lọc giá. Trả về tên, giá hiện tại, tồn kho, id.")
    public List<Map<String, Object>> searchProducts(String keyword, long budgetVnd) {
        String search = keyword == null || keyword.isBlank() ? null : keyword.strip();
        BigDecimal max = budgetVnd > 0 ? BigDecimal.valueOf(budgetVnd) : null;
        AiRequestTrace.catalog();
        return catalog.search(search, null, null, null, max, null, 0, 5).getContent();
    }

    @Tool(description = "Tìm nhạc cụ theo NGỮ NGHĨA thay vì từ khóa trùng khớp, ví dụ 'đàn dễ học cho trẻ nhỏ, ngân sách ít'. Nếu vector DB chưa bật thì tự trả về kết quả tìm kiếm từ khóa và báo mode.")
    public Map<String, Object> semanticSearchProducts(String naturalQuestion) {
        var result = semantic.search(naturalQuestion, 6);
        AiRequestTrace.catalog();
        if ("redis-vector".equals(result.get("mode")) && result.get("results") instanceof List<?> rows && !rows.isEmpty())
            AiRequestTrace.redis();
        return result;
    }

    @Tool(description = "Xem tạm tính giỏ hàng của khách ĐANG ĐĂNG NHẬP. Chỉ đọc, KHÔNG tạo đơn, KHÔNG thanh toán. couponCode để trống nếu không có.")
    public Map<String, Object> previewMyOrder(String couponCode) {
        if (current.optional() == null)
            return Map.of("error", "Khách hàng phải đăng nhập trước khi xem giỏ hàng");
        try {
            AiRequestTrace.catalog();
            return orders.preview(couponCode);
        } catch (RuntimeException ex) {
            return Map.of("error", "Không thể tạo bản tạm tính, hãy xem giỏ hàng/Checkout");
        }
    }

    @Tool(description = "Lấy bảng xếp hạng Hot Trend từ số người xem trang nhạc cụ trong 30 ngày, kèm số liệu thật và trạng thái đạt ngưỡng.")
    public List<Map<String, Object>> getHotTrendingProducts() {
        AiRequestTrace.catalog();
        return trends.hot(5);
    }

    @Tool(description = "Lấy bảng xếp hạng Best Seller dựa trên tổng số món thuộc đơn hàng DELIVERED 30 ngày gần đây, không dùng lượt xem.")
    public List<Map<String, Object>> getBestSellingProducts() {
        AiRequestTrace.catalog();
        return trends.bestSellers(5);
    }

    @Tool(description = "Lấy số lượt xem và số sản phẩm bán ra của một nhạc cụ theo productId từ database, không ước lượng.")
    public Map<String, Object> getProductStatistics(long productId) {
        AiRequestTrace.catalog();
        return trends.summary(productId);
    }
}
