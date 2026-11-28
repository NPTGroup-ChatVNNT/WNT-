package com.example.model

data class WordTemplate(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val defaultTitle: String,
    val defaultFolder: String,
    val headerText: String = "",
    val footerText: String = "",
    val pageColor: PageColor = PageColor.WHITE,
    val blocks: List<DocumentBlock>
)

object DocumentTemplates {
    val all: List<WordTemplate> = listOf(
        WordTemplate(
            id = "blank",
            name = "Văn bản trống",
            category = "Cơ bản",
            description = "Trang A4 chuẩn sạch sẽ để bắt đầu ngay",
            defaultTitle = "Tài liệu mới",
            defaultFolder = "Chung",
            blocks = listOf(
                DocumentBlock(
                    style = ParagraphStyleType.NORMAL,
                    text = ""
                )
            )
        ),
        WordTemplate(
            id = "report",
            name = "Báo cáo công việc",
            category = "Kinh doanh",
            description = "Cấu trúc chuyên nghiệp với tiêu đề, bảng số liệu và tóm tắt",
            defaultTitle = "Báo cáo tiến độ dự án",
            defaultFolder = "Công việc",
            headerText = "BÁO CÁO NỘI BỘ • CLOUDWORD",
            footerText = "Tài liệu công việc",
            blocks = listOf(
                DocumentBlock(
                    style = ParagraphStyleType.TITLE,
                    alignment = TextAlignType.LEFT,
                    text = "BÁO CÁO TIẾN ĐỘ DỰ ÁN",
                    spans = listOf(TextSpan(0, 21, bold = true, fontFamily = DocFontFamily.DISPLAY, fontSizeSp = 28, colorHex = "#1B56DB"))
                ),
                DocumentBlock(
                    style = ParagraphStyleType.SUBTITLE,
                    text = "Giai đoạn Quý IV • Cập nhật tự động trên đám mây",
                    spans = listOf(TextSpan(0, 49, italic = true, fontSizeSp = 16, colorHex = "#475569"))
                ),
                DocumentBlock(type = BlockType.DIVIDER),
                DocumentBlock(
                    style = ParagraphStyleType.HEADING_1,
                    text = "1. Tóm tắt điều hành",
                    spans = listOf(TextSpan(0, 20, bold = true, fontSizeSp = 20, colorHex = "#0F172A"))
                ),
                DocumentBlock(
                    style = ParagraphStyleType.NORMAL,
                    alignment = TextAlignType.JUSTIFY,
                    lineSpacing = 1.35f,
                    text = "Dự án đạt 92% các mốc quan trọng đúng hạn. Đội ngũ kỹ thuật và thiết kế đã hoàn thiện đồng bộ dữ liệu thời gian thực giữa điện thoại và máy tính."
                ),
                DocumentBlock(
                    style = ParagraphStyleType.HEADING_2,
                    text = "2. Bảng chỉ số KPI chính",
                    spans = listOf(TextSpan(0, 24, bold = true, fontSizeSp = 18, colorHex = "#1B56DB"))
                ),
                DocumentBlock(
                    type = BlockType.TABLE,
                    tableHeaderRow = true,
                    tableRows = listOf(
                        listOf("Hạng mục", "Mục tiêu", "Thực tế", "Trạng thái"),
                        listOf("Tốc độ đồng bộ", "< 300ms", "180ms", "Đạt"),
                        listOf("Độ ổn định", "99.9%", "99.95%", "Vượt mức"),
                        listOf("Phản hồi người dùng", "4.5 / 5", "4.8 / 5", "Tích cực")
                    )
                ),
                DocumentBlock(
                    style = ParagraphStyleType.HEADING_2,
                    text = "3. Hành động tiếp theo",
                    spans = listOf(TextSpan(0, 22, bold = true, fontSizeSp = 18, colorHex = "#1B56DB"))
                ),
                DocumentBlock(
                    listType = ListType.CHECKLIST,
                    checked = true,
                    text = "Kiểm duyệt nội dung và số liệu tài chính"
                ),
                DocumentBlock(
                    listType = ListType.CHECKLIST,
                    checked = false,
                    text = "Xuất bản PDF gửi ban giám đốc trước thứ Sáu"
                )
            )
        ),
        WordTemplate(
            id = "cv",
            name = "CV Xin việc hiện đại",
            category = "Cá nhân",
            description = "Hồ sơ ứng tuyển bố cục rõ ràng, nổi bật kinh nghiệm",
            defaultTitle = "CV Ứng Tuyển - Họ và Tên",
            defaultFolder = "Cá nhân",
            blocks = listOf(
                DocumentBlock(
                    style = ParagraphStyleType.TITLE,
                    alignment = TextAlignType.CENTER,
                    text = "NGUYỄN VĂN A",
                    spans = listOf(TextSpan(0, 12, bold = true, fontFamily = DocFontFamily.DISPLAY, fontSizeSp = 28, colorHex = "#1B56DB"))
                ),
                DocumentBlock(
                    style = ParagraphStyleType.SUBTITLE,
                    alignment = TextAlignType.CENTER,
                    text = "Chuyên viên Phát triển Sản phẩm • Hà Nội • email@example.com",
                    spans = listOf(TextSpan(0, 62, fontSizeSp = 14, colorHex = "#475569"))
                ),
                DocumentBlock(type = BlockType.DIVIDER),
                DocumentBlock(
                    style = ParagraphStyleType.HEADING_1,
                    text = "MỤC TIÊU NGHỀ NGHIỆP",
                    spans = listOf(TextSpan(0, 20, bold = true, fontSizeSp = 18, colorHex = "#1B56DB"))
                ),
                DocumentBlock(
                    style = ParagraphStyleType.NORMAL,
                    lineSpacing = 1.3f,
                    text = "Ứng dụng kinh nghiệm 4 năm quản lý sản phẩm số và tối ưu trải nghiệm đa nền tảng để nâng cao hiệu suất vận hành cho doanh nghiệp."
                ),
                DocumentBlock(
                    style = ParagraphStyleType.HEADING_1,
                    text = "KINH NGHIỆM LÀM VIỆC",
                    spans = listOf(TextSpan(0, 20, bold = true, fontSizeSp = 18, colorHex = "#1B56DB"))
                ),
                DocumentBlock(
                    listType = ListType.BULLET,
                    text = "2023 – Hiện tại: Product Manager tại Công ty Công nghệ ABC",
                    spans = listOf(TextSpan(0, 16, bold = true))
                ),
                DocumentBlock(
                    listType = ListType.BULLET,
                    text = "2021 – 2023: Chuyên viên Phân tích Nghiệp vụ tại Tập đoàn XYZ",
                    spans = listOf(TextSpan(0, 12, bold = true))
                ),
                DocumentBlock(
                    style = ParagraphStyleType.HEADING_1,
                    text = "KỸ NĂNG CHUYÊN MÔN",
                    spans = listOf(TextSpan(0, 19, bold = true, fontSizeSp = 18, colorHex = "#1B56DB"))
                ),
                DocumentBlock(
                    type = BlockType.TABLE,
                    tableHeaderRow = true,
                    tableRows = listOf(
                        listOf("Nhóm kỹ năng", "Chi tiết"),
                        listOf("Quản lý dự án", "Agile / Scrum, Jira, Lập kế hoạch lộ trình"),
                        listOf("Công cụ văn phòng", "Soạn thảo nâng cao, Phân tích dữ liệu, Thuyết trình")
                    )
                )
            )
        ),
        WordTemplate(
            id = "meeting",
            name = "Biên bản cuộc họp",
            category = "Kinh doanh",
            description = "Ghi chú nhanh thành phần tham dự, quyết định và đầu việc",
            defaultTitle = "Biên bản họp tuần",
            defaultFolder = "Công việc",
            headerText = "BIÊN BẢN CUỘC HỌP",
            blocks = listOf(
                DocumentBlock(
                    style = ParagraphStyleType.HEADING_1,
                    text = "BIÊN BẢN CUỘC HỌP TUẦN",
                    spans = listOf(TextSpan(0, 23, bold = true, fontSizeSp = 22, colorHex = "#1B56DB"))
                ),
                DocumentBlock(
                    style = ParagraphStyleType.QUOTE,
                    text = "Thời gian: 09:00 • Địa điểm: Phòng họp trực tuyến • Chủ trì: Trưởng nhóm"
                ),
                DocumentBlock(
                    style = ParagraphStyleType.HEADING_2,
                    text = "Nội dung thảo luận chính",
                    spans = listOf(TextSpan(0, 24, bold = true, fontSizeSp = 17))
                ),
                DocumentBlock(
                    listType = ListType.NUMBERED,
                    text = "Rà soát tiến độ tuần trước và các điểm nghẽn."
                ),
                DocumentBlock(
                    listType = ListType.NUMBERED,
                    text = "Thống nhất kế hoạch phát hành tính năng đồng bộ đám mây."
                ),
                DocumentBlock(
                    style = ParagraphStyleType.HEADING_2,
                    text = "Phân công công việc",
                    spans = listOf(TextSpan(0, 19, bold = true, fontSizeSp = 17))
                ),
                DocumentBlock(
                    type = BlockType.TABLE,
                    tableHeaderRow = true,
                    tableRows = listOf(
                        listOf("Đầu việc", "Phụ trách", "Hạn chót"),
                        listOf("Hoàn thiện tài liệu hướng dẫn", "Minh Anh", "Thứ 4"),
                        listOf("Kiểm thử giao diện desktop", "Hoàng Nam", "Thứ 6")
                    )
                )
            )
        ),
        WordTemplate(
            id = "letter",
            name = "Thư & Đơn trang trọng",
            category = "Học tập",
            description = "Định dạng thư chuẩn mực với font Serif trang nhã",
            defaultTitle = "Đơn đề xuất / Thư trao đổi",
            defaultFolder = "Học tập",
            pageColor = PageColor.CREAM,
            blocks = listOf(
                DocumentBlock(
                    style = ParagraphStyleType.NORMAL,
                    alignment = TextAlignType.CENTER,
                    text = "CỘNG HÒA XÃ HỘI CHỦ NGHĨA VIỆT NAM\nĐộc lập - Tự do - Hạnh phúc",
                    spans = listOf(
                        TextSpan(0, 38, bold = true, fontFamily = DocFontFamily.SERIF, fontSizeSp = 15),
                        TextSpan(39, 66, bold = true, underline = true, fontFamily = DocFontFamily.SERIF, fontSizeSp = 15)
                    )
                ),
                DocumentBlock(
                    style = ParagraphStyleType.HEADING_1,
                    alignment = TextAlignType.CENTER,
                    text = "THƯ ĐỀ XUẤT HỢP TÁC",
                    spans = listOf(TextSpan(0, 19, bold = true, fontFamily = DocFontFamily.SERIF, fontSizeSp = 21))
                ),
                DocumentBlock(
                    style = ParagraphStyleType.NORMAL,
                    alignment = TextAlignType.JUSTIFY,
                    lineSpacing = 1.5f,
                    text = "Kính gửi: Ban Lãnh đạo Quý Đơn vị,\n\nChúng tôi trân trọng gửi đến Quý Đơn vị đề xuất hợp tác triển khai giải pháp làm việc số hóa đa nền tảng giúp tối ưu chi phí và đồng bộ tài liệu tức thì.",
                    spans = listOf(TextSpan(0, 37, bold = true, fontFamily = DocFontFamily.SERIF))
                ),
                DocumentBlock(
                    style = ParagraphStyleType.NORMAL,
                    alignment = TextAlignType.RIGHT,
                    text = "Trân trọng,\nĐại diện nhóm thực hiện",
                    spans = listOf(TextSpan(0, 10, italic = true, fontFamily = DocFontFamily.SERIF))
                )
            )
        )
    )
}
