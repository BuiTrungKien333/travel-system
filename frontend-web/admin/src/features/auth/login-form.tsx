"use client";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import {
  ArrowRight,
  Compass,
  Eye,
  EyeOff,
  MapPin,
  ShieldCheck,
} from "lucide-react";
import { loginSchema } from "@/lib/contracts";
import { errorMessage } from "@/lib/errors";
import { Banner, Brand, Button } from "@/components/ui";
import { useSignIn } from "./api";

export function LoginForm({ notice }: { notice?: string }) {
  const login = useSignIn();
  const [visible, setVisible] = useState(false);
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<{ email: string; password: string }>({
    resolver: zodResolver(loginSchema),
    defaultValues: { email: "", password: "" },
  });

  return (
    <main className="min-h-dvh bg-[#f2f6f5] lg:grid lg:grid-cols-[1.1fr_1fr] lg:p-4 xl:p-6">
      <aside className="login-art relative hidden min-h-[650px] flex-col justify-between overflow-hidden p-10 text-white lg:flex xl:p-14">
        <Brand light />
        <div className="login-map" aria-hidden="true">
          <span className="login-map-route" />
          <span className="login-map-start" />
          <span className="login-map-pin">
            <MapPin size={27} strokeWidth={1.7} />
          </span>
          <Compass className="login-map-compass" size={38} strokeWidth={1.25} />
        </div>
        <div className="relative max-w-md">
          <p className="text-4xl font-semibold leading-tight tracking-tight xl:text-5xl">
            Trung tâm vận hành WeGo
          </p>
          <p className="mt-4 max-w-xs text-base leading-7 text-[#c1d9d6]">
            Quản lý tài khoản, địa điểm và kho tri thức AI của WeGo.
          </p>
        </div>
      </aside>
      <section className="flex min-h-dvh flex-col px-5 py-7 sm:px-10 lg:min-h-0">
        <div className="mx-auto w-full max-w-md lg:hidden">
          <Brand />
        </div>
        <div className="my-auto py-8">
          <div className="login-card mx-auto w-full max-w-md bg-white p-6 sm:p-9">
            <div className="mb-7">
              <div className="mb-5 grid size-12 place-items-center rounded-full bg-[#e3f2ee] text-[#1b665e]">
                <ShieldCheck size={24} aria-hidden="true" />
              </div>
              <h1 className="text-[1.75rem] font-semibold leading-tight tracking-tight text-ink sm:text-[2rem]">
                Đăng nhập quản trị
              </h1>
              <p className="mt-3 text-sm leading-6 text-muted">
                Sử dụng tài khoản quản trị viên đã được cấp quyền.
              </p>
            </div>
            {notice === "expired" ? (
              <Banner error>
                Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.
              </Banner>
            ) : notice === "logout-incomplete" ? (
              <Banner error>
                Đã đóng phiên trên trình duyệt. Chưa xác nhận được việc thu hồi
                phiên ở backend.
              </Banner>
            ) : null}
            <form
              className="mt-5 space-y-5"
              onSubmit={handleSubmit(async (values) => {
                try {
                  await login.mutateAsync(values);
                } catch {
                  /* Mutation state renders the failure below. */
                }
              })}
            >
              <div>
                <label htmlFor="email" className="label">
                  Email quản trị
                </label>
                <input
                  id="email"
                  type="email"
                  autoComplete="username"
                  autoFocus
                  className="input"
                  placeholder="admin@your-company.vn"
                  aria-invalid={!!errors.email}
                  aria-describedby={errors.email ? "email-error" : undefined}
                  {...register("email")}
                />
                {errors.email ? (
                  <p id="email-error" className="field-error">
                    {errors.email.message}
                  </p>
                ) : null}
              </div>
              <div>
                <label htmlFor="password" className="label">
                  Mật khẩu
                </label>
                <div className="relative">
                  <input
                    id="password"
                    type={visible ? "text" : "password"}
                    autoComplete="current-password"
                    className="input pr-12"
                    placeholder="Nhập mật khẩu của bạn"
                    aria-invalid={!!errors.password}
                    aria-describedby={
                      errors.password ? "password-error" : undefined
                    }
                    {...register("password")}
                  />
                  <button
                    type="button"
                    className="absolute right-0.5 top-0.5 grid size-11 place-items-center rounded-lg text-muted hover:bg-canvas"
                    aria-label={visible ? "Ẩn mật khẩu" : "Hiện mật khẩu"}
                    aria-pressed={visible}
                    onClick={() => setVisible(!visible)}
                  >
                    {visible ? <EyeOff size={18} /> : <Eye size={18} />}
                  </button>
                </div>
                {errors.password ? (
                  <p id="password-error" className="field-error">
                    {errors.password.message}
                  </p>
                ) : null}
              </div>
              {login.isError ? (
                <Banner error>{errorMessage(login.error)}</Banner>
              ) : null}
              <Button
                type="submit"
                busy={login.isPending}
                className="w-full justify-between py-3.5"
              >
                Đăng nhập
                <ArrowRight size={17} aria-hidden="true" />
              </Button>
            </form>
          </div>
        </div>
      </section>
    </main>
  );
}
