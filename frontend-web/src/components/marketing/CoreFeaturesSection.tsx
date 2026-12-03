import { Sparkles, Map, CloudSun, Camera, Compass } from "lucide-react";

const features = [
  {
    icon: Sparkles,
    title: "Lịch trình thông minh",
    description:
      "AI đề xuất thứ tự ghé thăm tối ưu theo khoảng cách và thời gian mở cửa. Bạn luôn là người quyết định cuối cùng.",
  },
  {
    icon: Map,
    title: "Bản đồ tương tác trực quan",
    description:
      "Tuyến đường từng ngày hiển thị liền mạch trên Google Maps, tự động đồng bộ khi bạn xem hay chọn địa điểm.",
  },
  {
    icon: CloudSun,
    title: "Ngữ cảnh thời tiết",
    description:
      "Cung cấp thông tin thời tiết dự kiến từng ngày để bạn chủ động điều chỉnh hoạt động ngoài trời hay trong nhà.",
  },
  {
    icon: Camera,
    title: "Kho kỷ niệm & ảnh chụp",
    description:
      "Lưu giữ ảnh chụp gắn liền với từng địa điểm bạn đã ghé thăm. Xem lại theo dạng lưới hoặc dòng thời gian như một cuốn nhật ký.",
  },
  {
    icon: Compass,
    title: "Hành trình 63 tỉnh thành",
    description:
      "Ghi nhận bước chân khám phá khắp dải đất Việt Nam. Mỗi chuyến đi và kỷ niệm sẽ đánh dấu một vùng đất mới được chinh phục.",
  },
];

export function CoreFeaturesSection() {
  return (
    <section id="features" className="scroll-mt-20 border-b border-border/60 bg-background py-14 lg:py-20">
      <div className="mx-auto max-w-7xl px-5 sm:px-8">

        {/* Section Header */}
        <div className="max-w-2xl">
          <p className="text-xs uppercase tracking-widest text-primary font-semibold">
            Tính năng cốt lõi
          </p>
          <h2 className="mt-2 font-serif text-3xl font-medium tracking-tight text-foreground sm:text-4xl lg:text-5xl">
            Được thiết kế cho trải nghiệm du lịch thực tế
          </h2>
          <p className="mt-3 text-sm sm:text-base text-muted-foreground leading-relaxed">
            Không rườm rà, không phức tạp. Mọi tính năng đều tập trung vào việc giúp bạn lên kế hoạch nhanh và tận hưởng chuyến đi trọn vẹn.
          </p>
        </div>

        {/* Feature Grid */}
        <div className="mt-9 grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {features.map((item) => (
            <div
              key={item.title}
              className="flex flex-col space-y-3 rounded-2xl border border-border/70 bg-[#f8f7ef] p-5 sm:p-6"
            >
              <div className="flex items-center gap-3">
                <item.icon className="h-5 w-5 text-primary" />
                <h3 className="text-base font-semibold text-foreground">
                  {item.title}
                </h3>
              </div>
              <p className="text-sm text-muted-foreground leading-relaxed">
                {item.description}
              </p>
            </div>
          ))}
        </div>

      </div>
    </section>
  );
}
