"use client";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import Image from "next/image";
import { ArrowRight, Eye, EyeOff, MapPin } from "lucide-react";
import { loginSchema } from "@/lib/contracts";
import { errorMessage } from "@/lib/errors";
import { Banner, Brand, Button } from "@/components/ui";
import { useSignIn } from "./api";
import haLong from "./login-ha-long.webp";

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
    <main className="login-page min-h-dvh lg:grid lg:grid-cols-[1fr_1.05fr]">
      <section className="flex min-h-dvh flex-col px-6 py-8 sm:px-12 lg:px-16 xl:px-[5.5rem]">
        <div className="mx-auto w-full max-w-sm lg:mx-0">
          <Brand />
        </div>
        <div className="my-auto py-12">
          <div className="login-card mx-auto w-full max-w-sm">
            <div className="mb-9">
              <h1 className="login-heading text-[2rem] leading-tight tracking-tight sm:text-[2.5rem]">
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
              className="mt-5 space-y-6"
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
                placeholder="name@example.com"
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
      <figure className="login-photo relative m-4 hidden overflow-hidden lg:block xl:m-6">
        <Image
          src={haLong}
          alt=""
          fill
          sizes="(min-width: 1024px) 52vw, 1px"
          className="object-cover object-center"
        />
        <figcaption className="absolute inset-x-0 bottom-0 flex items-center gap-2.5 px-8 pb-8 pt-20 text-sm font-medium text-white xl:px-10 xl:pb-10">
          <MapPin size={17} aria-hidden="true" />
          Vịnh Hạ Long, Quảng Ninh
        </figcaption>
      </figure>
    </main>
  );
}
