package com.example.model

import java.util.UUID

enum class SlideLayoutType(val label: String) {
    TITLE_SLIDE("Trang bìa tiêu đề"),
    TITLE_AND_CONTENT("Tiêu đề & Nội dung"),
    TWO_COLUMNS("Hai cột so sánh"),
    IMAGE_AND_TEXT("Hình ảnh & Nội dung"),
    QUOTE_SLIDE("Trích dẫn nổi bật"),
    SECTION_HEADER("Tiêu đề phần (Section)"),
    KEY_METRICS("Số liệu nổi bật (KPI)"),
    BLANK_FREE("Trang trống tự do");

    companion object {
        fun safeValueOf(raw: String?): SlideLayoutType =
            entries.firstOrNull { it.name == raw } ?: TITLE_AND_CONTENT
    }
}

enum class SlideTransitionType(val label: String) {
    NONE("Không hiệu ứng"),
    FADE("Mờ dần (Fade)"),
    SLIDE_HORIZONTAL("Trượt ngang (Push)"),
    ZOOM("Phóng to (Zoom)");

    companion object {
        fun safeValueOf(raw: String?): SlideTransitionType =
            entries.firstOrNull { it.name == raw } ?: SLIDE_HORIZONTAL
    }
}

enum class SlideThemePreset(
    val label: String,
    val backgroundHex: String,
    val titleHex: String,
    val bodyHex: String,
    val accentHex: String
) {
    WNT_BLUE("Xanh WNT", "#FFFFFF", "#0F172A", "#334155", "#1B56DB"),
    DARK_KEYNOTE("Tối Sang trọng", "#0F172A", "#F8FAFC", "#CBD5E1", "#60A5FA"),
    WARM_ACADEMIC("Kem Học thuật", "#FAF6EC", "#1E293B", "#475569", "#B45309"),
    EMERALD_TECH("Xanh Ngọc", "#F0FDF4", "#064E3B", "#1F2937", "#059669"),
    ROYAL_INDIGO("Chàm Hiện đại", "#EEF2FF", "#1E1B4B", "#312E81", "#4F46E5"),
    CORAL_MODERN("San hô Năng động", "#FFF7ED", "#7C2D12", "#431407", "#EA580C"),
    MIDNIGHT_GOLD("Đêm Vàng Đẳng cấp", "#111827", "#FEF3C7", "#E5E7EB", "#F59E0B"),
    TEAL_CORPORATE("Doanh nghiệp Thanh lịch", "#F0FDFA", "#134E4A", "#334155", "#0D9488");

    companion object {
        fun safeValueOf(raw: String?): SlideThemePreset =
            entries.firstOrNull { it.name == raw } ?: WNT_BLUE
    }
}

data class SlideItem(
    val slideId: String = UUID.randomUUID().toString().take(12),
    val layout: SlideLayoutType = SlideLayoutType.TITLE_AND_CONTENT,
    val title: String = "Tiêu đề trang trình bày",
    val body: String = "• Ý chính thứ nhất\n• Ý chính thứ hai",
    val secondaryBody: String = "",
    val speakerNotes: String = "",
    val imageDataBase64: String = "",
    val fontFamily: DocFontFamily = DocFontFamily.TIMES_NEW_ROMAN,
    val titleSizeSp: Int = 26,
    val bodySizeSp: Int = 16,
    val titleBold: Boolean = true,
    val titleItalic: Boolean = false,
    val titleUnderline: Boolean = false,
    val titleColorHex: String = "",
    val titleAlign: TextAlignType = TextAlignType.LEFT,
    val bodyBold: Boolean = false,
    val bodyItalic: Boolean = false,
    val bodyUnderline: Boolean = false,
    val bodyColorHex: String = "",
    val bodyAlign: TextAlignType = TextAlignType.LEFT,
    val customBgHex: String = "",
    val transition: SlideTransitionType = SlideTransitionType.SLIDE_HORIZONTAL,
    val highlightMetric: String = "",
    val highlightCaption: String = ""
)

data class PresentationDeck(
    val id: String = UUID.randomUUID().toString().take(12),
    val title: String = "Bài thuyết trình mới",
    val theme: SlideThemePreset = SlideThemePreset.WNT_BLUE,
    val slides: List<SlideItem> = listOf(
        SlideItem(
            layout = SlideLayoutType.TITLE_SLIDE,
            title = "BÀI THUYẾT TRÌNH MỚI",
            body = "Soạn thảo bằng WNT PowerPoint • Trợ lý NPTAi",
            fontFamily = DocFontFamily.TIMES_NEW_ROMAN,
            titleAlign = TextAlignType.CENTER,
            bodyAlign = TextAlignType.CENTER
        )
    ),
    val showSlideNumbers: Boolean = true,
    val showHeaderBar: Boolean = true,
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class PresentationTemplate(
    val id: String,
    val name: String,
    val description: String,
    val theme: SlideThemePreset,
    val slides: List<SlideItem>
)

object PresentationTemplates {
    val all: List<PresentationTemplate> = listOf(
        PresentationTemplate(
            id = "business_pitch",
            name = "Thuyết trình Dự án",
            description = "5 trang chuyên nghiệp: Bìa, Mục tiêu, KPI nổi bật, So sánh 2 cột & Kết luận",
            theme = SlideThemePreset.WNT_BLUE,
            slides = listOf(
                SlideItem(
                    layout = SlideLayoutType.TITLE_SLIDE,
                    title = "KẾ HOẠCH TRIỂN KHAI DỰ ÁN",
                    body = "Báo cáo tổng quan & Lộ trình thực hiện",
                    fontFamily = DocFontFamily.TIMES_NEW_ROMAN,
                    titleAlign = TextAlignType.CENTER,
                    bodyAlign = TextAlignType.CENTER
                ),
                SlideItem(
                    layout = SlideLayoutType.TITLE_AND_CONTENT,
                    title = "Mục tiêu trọng tâm",
                    body = "• Tối ưu quy trình soạn thảo và chia sẻ tài liệu đa nền tảng\n• Tích hợp trí tuệ nhân tạo NPTAi hỗ trợ biên tập nhanh\n• Đồng bộ tức thì qua Google Drive và đám mây",
                    fontFamily = DocFontFamily.CALIBRI
                ),
                SlideItem(
                    layout = SlideLayoutType.KEY_METRICS,
                    title = "Hiệu suất & Kết quả kỳ vọng",
                    highlightMetric = "+45%",
                    highlightCaption = "Tăng tốc độ hoàn thiện văn bản & slide",
                    body = "• Tiết kiệm thời gian định dạng thủ công\n• Trình chiếu mượt mà trên điện thoại và máy tính\n• Xuất PDF sắc nét chỉ với một chạm",
                    fontFamily = DocFontFamily.CALIBRI,
                    transition = SlideTransitionType.ZOOM
                ),
                SlideItem(
                    layout = SlideLayoutType.TWO_COLUMNS,
                    title = "Phân tích Hiện trạng & Giải pháp",
                    body = "Thách thức:\n• Tốn thời gian tổng hợp thủ công\n• Khó chỉnh sửa đồng thời trên điện thoại",
                    secondaryBody = "Giải pháp WNT:\n• Soạn thảo Word & PowerPoint mọi lúc\n• Xuất PDF & lưu Google Drive chỉ 1 chạm",
                    fontFamily = DocFontFamily.CALIBRI
                ),
                SlideItem(
                    layout = SlideLayoutType.QUOTE_SLIDE,
                    title = "\"Công nghệ giúp ý tưởng được truyền tải rõ ràng và nhanh chóng hơn.\"",
                    body = "Cảm ơn Quý vị đã lắng nghe!",
                    fontFamily = DocFontFamily.DISPLAY,
                    titleAlign = TextAlignType.CENTER,
                    bodyAlign = TextAlignType.CENTER,
                    transition = SlideTransitionType.FADE
                )
            )
        ),
        PresentationTemplate(
            id = "academic_seminar",
            name = "Báo cáo Học thuật",
            description = "Font Times New Roman trang nhã, phù hợp luận văn & bài giảng",
            theme = SlideThemePreset.WARM_ACADEMIC,
            slides = listOf(
                SlideItem(
                    layout = SlideLayoutType.TITLE_SLIDE,
                    title = "CHUYÊN ĐỀ NGHIÊN CỨU KHOA HỌC",
                    body = "Trình bày bởi: Nhóm Nghiên Cứu • Phông chữ Times New Roman",
                    fontFamily = DocFontFamily.TIMES_NEW_ROMAN,
                    titleAlign = TextAlignType.CENTER,
                    bodyAlign = TextAlignType.CENTER
                ),
                SlideItem(
                    layout = SlideLayoutType.SECTION_HEADER,
                    title = "PHẦN I. CƠ SỞ LÝ LUẬN & PHƯƠNG PHÁP",
                    body = "Tổng hợp tài liệu tham khảo và khung phân tích",
                    fontFamily = DocFontFamily.TIMES_NEW_ROMAN,
                    titleAlign = TextAlignType.CENTER,
                    bodyAlign = TextAlignType.CENTER,
                    transition = SlideTransitionType.FADE
                ),
                SlideItem(
                    layout = SlideLayoutType.TITLE_AND_CONTENT,
                    title = "1. Đặt vấn đề & Phạm vi nghiên cứu",
                    body = "• Bối cảnh và lý do chọn đề tài\n• Đối tượng và phương pháp phân tích\n• Kết quả kỳ vọng và đóng góp thực tiễn",
                    fontFamily = DocFontFamily.TIMES_NEW_ROMAN
                )
            )
        ),
        PresentationTemplate(
            id = "dark_keynote",
            name = "Keynote Nền Tối",
            description = "Nền tối hiện đại, nổi bật khi trình chiếu hội thảo",
            theme = SlideThemePreset.DARK_KEYNOTE,
            slides = listOf(
                SlideItem(
                    layout = SlideLayoutType.TITLE_SLIDE,
                    title = "RA MẮT SẢN PHẨM MỚI",
                    body = "Đổi mới trải nghiệm văn phòng di động",
                    fontFamily = DocFontFamily.MONTSERRAT,
                    titleAlign = TextAlignType.CENTER,
                    bodyAlign = TextAlignType.CENTER
                ),
                SlideItem(
                    layout = SlideLayoutType.TITLE_AND_CONTENT,
                    title = "Điểm nổi bật",
                    body = "• Hiệu suất vượt trội trên điện thoại và máy tính\n• Soạn thảo bằng giọng nói tiếng Việt chính xác\n• Mở và đọc PDF, Word, PowerPoint liền mạch",
                    fontFamily = DocFontFamily.SANS
                )
            )
        ),
        PresentationTemplate(
            id = "quarterly_review",
            name = "Báo cáo Số liệu KPI",
            description = "Chủ đề Doanh nghiệp Thanh lịch với trang tổng kết số liệu trực quan",
            theme = SlideThemePreset.TEAL_CORPORATE,
            slides = listOf(
                SlideItem(
                    layout = SlideLayoutType.TITLE_SLIDE,
                    title = "BÁO CÁO HIỆU SUẤT QUÝ",
                    body = "Tổng kết chỉ số tăng trưởng & Định hướng giai đoạn tiếp theo",
                    fontFamily = DocFontFamily.SANS,
                    titleAlign = TextAlignType.CENTER,
                    bodyAlign = TextAlignType.CENTER
                ),
                SlideItem(
                    layout = SlideLayoutType.KEY_METRICS,
                    title = "Chỉ số nổi bật trong kỳ",
                    highlightMetric = "98.4%",
                    highlightCaption = "Tỷ lệ hoàn thành mục tiêu đúng hạn",
                    body = "• Doanh thu tăng trưởng ổn định\n• Tối ưu chi phí vận hành 18%\n• Mở rộng 3 thị trường trọng điểm",
                    fontFamily = DocFontFamily.SANS,
                    transition = SlideTransitionType.ZOOM
                ),
                SlideItem(
                    layout = SlideLayoutType.TWO_COLUMNS,
                    title = "Ưu tiên hành động tiếp theo",
                    body = "Quý tới:\n• Chuẩn hóa quy trình báo cáo\n• Đẩy mạnh chuyển đổi số nội bộ",
                    secondaryBody = "Nguồn lực cần thiết:\n• Đào tạo nhân sự công cụ WNT\n• Đồng bộ dữ liệu trên Google Drive",
                    fontFamily = DocFontFamily.SANS
                )
            )
        ),
        PresentationTemplate(
            id = "blank_deck",
            name = "Bài trình bày Trống",
            description = "Bắt đầu nhanh từ trang bìa tinh gọn để tự do sáng tạo",
            theme = SlideThemePreset.WNT_BLUE,
            slides = listOf(
                SlideItem(
                    layout = SlideLayoutType.TITLE_SLIDE,
                    title = "TIÊU ĐỀ BÀI THUYẾT TRÌNH",
                    body = "Nhấn vào đây để thêm phụ đề hoặc tên tác giả",
                    fontFamily = DocFontFamily.TIMES_NEW_ROMAN,
                    titleAlign = TextAlignType.CENTER,
                    bodyAlign = TextAlignType.CENTER
                )
            )
        )
    )
}
