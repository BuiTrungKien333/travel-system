import Image from "next/image";

export default function AuthLayout({ children }: { children: React.ReactNode }) {
  return (
    <main className="flex-1 bg-[#f8f7ef] px-5 py-8 sm:px-8 lg:py-12">
      <div className="mx-auto grid max-w-6xl overflow-hidden rounded-3xl border border-border bg-card md:min-h-[36rem] md:grid-cols-2">
        <div className="relative hidden bg-[#698982] md:block">
          <Image
            src="/travel/ha-long-bay.webp"
            alt=""
            fill
            sizes="(max-width: 767px) 1px, 50vw"
            className="object-cover object-[58%_center]"
          />
        </div>
        <div className="flex items-center justify-center px-6 py-10 sm:px-10">
          <div className="w-full max-w-sm">{children}</div>
        </div>
      </div>
    </main>
  );
}
