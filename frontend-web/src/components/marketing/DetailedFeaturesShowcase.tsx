import { CheckCircle2, Car, Calendar } from "lucide-react";

export function DetailedFeaturesShowcase() {
  const sampleTimeline = [
    {
      time: "08:00",
      title: "Bún chả cá Hòn 113",
      category: "Ăn sáng · Đặc sản",
      duration: "1 giờ",
      distance: "Khởi hành",
      visited: true,
    },
    {
      time: "09:30",
      title: "Bãi biển Mỹ Khê",
      category: "Bãi biển · Tự do",
      duration: "2 giờ 15 phút",
      distance: "4.5 km · 12 phút",
      visited: true,
    },
    {
      time: "12:00",
      title: "Cơm Niêu Nhà Đỏ 2",
      category: "Ẩm thực địa phương",
      duration: "1 giờ 30 phút",
      distance: "2.1 km · 8 phút",
      visited: false,
    },
    {
      time: "15:00",
      title: "Ngũ Hành Sơn & Làng đá Non Nước",
      category: "Tham quan văn hóa",
      duration: "2 giờ",
      distance: "7.8 km · 15 phút",
      visited: false,
    },
  ];

  return (
    <section id="showcase" className="scroll-mt-20 border-b border-border/60 bg-[#f8f7ef] py-14 lg:py-20">
      <div className="mx-auto max-w-7xl px-5 sm:px-8">

        <div className="grid grid-cols-1 items-center gap-8 lg:grid-cols-12 lg:gap-12">

          {/* Left Text Narrative */}
          <div className="lg:col-span-5 space-y-6">
            <div className="inline-flex items-center gap-1.5 text-xs font-semibold text-primary uppercase tracking-wider">
              <Calendar className="h-3.5 w-3.5" />
              <span>Giao diện thực tế</span>
            </div>

            <h2 className="font-serif text-3xl font-medium leading-tight tracking-tight text-foreground sm:text-4xl lg:text-5xl">
              Nhịp điệu hành trình rõ ràng, trực quan theo từng ngày
            </h2>

            <p className="text-sm sm:text-base text-muted-foreground leading-relaxed">
              Mỗi ngày là một trang hành trình liền mạch: từ giờ bắt đầu, thời lượng gợi ý cho tới khoảng cách lái xe giữa các chặng. Không còn cảm giác bối rối khi tìm đường hay lo lắng muộn giờ.
            </p>

            <div className="pt-2 border-t border-border/60 grid grid-cols-2 gap-4">
              <div>
                <p className="text-xl font-bold text-foreground">01</p>
                <p className="text-xs text-muted-foreground mt-0.5">Kéo thả sắp xếp linh hoạt</p>
              </div>
              <div>
                <p className="text-xl font-bold text-foreground">02</p>
                <p className="text-xs text-muted-foreground mt-0.5">Tự động tính chặng di chuyển</p>
              </div>
            </div>
          </div>

          {/* Right High-Fidelity UI Card */}
          <div className="min-w-0 rounded-3xl border border-[#335e50] bg-[#183d31] p-4 text-white sm:p-8 lg:col-span-7">
            <div className="flex flex-wrap items-center justify-between gap-3 border-b border-white/25 pb-5">
              <div>
                <span className="text-xs font-semibold text-emerald-100">Ngày 1 trong 4 ngày</span>
                <h3 className="mt-0.5 text-lg font-bold text-white">Khám phá ẩm thực & bờ biển</h3>
              </div>
              <span className="rounded-md bg-white/10 px-2.5 py-1 text-xs font-medium text-white/90">
                4 địa điểm · 15.4 km
              </span>
            </div>

            {/* Simulated Timeline */}
            <div className="mt-6 space-y-4">
              {sampleTimeline.map((place, idx) => (
                <div key={idx} className="relative flex items-start gap-2 sm:gap-4">
                  {/* Time column */}
                  <div className="w-10 shrink-0 pt-0.5 text-right sm:w-14">
                    <span className="font-mono text-xs font-semibold text-white/90">{place.time}</span>
                  </div>

                  {/* Dot & line */}
                  <div className="relative flex flex-col items-center">
                    <div className={`h-3 w-3 rounded-full mt-1 shrink-0 ${
                      place.visited ? 'bg-emerald-200 ring-4 ring-emerald-100/20' : 'bg-white/45'
                    }`} />
                    {idx < sampleTimeline.length - 1 && (
                      <div className="my-1 h-16 w-px bg-white/30" />
                    )}
                  </div>

                  {/* Content */}
                  <div className="min-w-0 flex-1 rounded-lg border border-white/20 bg-white/5 p-3">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <h4 className="text-sm font-semibold text-white">
                        {place.title}
                      </h4>
                      {place.visited && (
                        <span className="flex items-center gap-1 text-[11px] font-medium text-emerald-600 bg-emerald-50 px-2 py-0.5 rounded">
                          <CheckCircle2 className="h-3 w-3" />
                          Đã ghé
                        </span>
                      )}
                    </div>
                    <p className="mt-1 text-xs text-white/85">
                      {place.category} · {place.duration}
                    </p>
                    {place.distance !== "Khởi hành" && (
                      <div className="flex items-center gap-1.5 text-[11px] mt-2 border-t border-white/20 pt-2 text-white/80">
                        <Car className="h-3 w-3 text-emerald-200" />
                        <span>Chặng tiếp theo: {place.distance}</span>
                      </div>
                    )}
                  </div>
                </div>
              ))}
            </div>
          </div>

        </div>

      </div>
    </section>
  );
}
