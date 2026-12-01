"use client";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import {
  ArrowRight,
  Database,
  Eye,
  EyeOff,
  LockKeyhole,
  Mail,
  MapPin,
  UsersRound,
} from "lucide-react";
import { loginSchema } from "@/lib/contracts";
import { errorMessage } from "@/lib/errors";
import { Banner, Brand, Button } from "@/components/ui";
import { useSignIn } from "./api";
import { AuroraBackground } from "./aurora-background";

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
    <main className="login-page">
      <div className="login-waves" aria-hidden="true">
        <AuroraBackground />
        <div className="login-wave login-wave-back" />
        <div className="login-wave login-wave-front" />
      </div>
      <div className="login-layout">
        <header className="login-brand">
          <Brand />
        </header>
        <div className="login-content">
          <div className="login-intro">
            <ul
              className="login-feature-list"
              aria-label="Tính năng WeGo Admin"
            >
              <li className="login-feature">
                <UsersRound size={16} aria-hidden="true" />
                Quản lý tài khoản
              </li>
              <li className="login-feature">
                <MapPin size={16} aria-hidden="true" />
                Duyệt địa điểm
              </li>
              <li className="login-feature">
                <Database size={16} aria-hidden="true" />
                Theo dõi kho tri thức AI
              </li>
            </ul>
            <p className="login-intro-title">
              We<span>Go</span>
            </p>
            <p className="login-intro-subtitle">Bảng điều khiển quản trị</p>
          </div>
          <section className="login-card" aria-labelledby="login-title">
            <div className="login-card-heading">
              <span className="login-card-icon" aria-hidden="true">
                <LockKeyhole size={20} />
              </span>
              <h1 id="login-title">Đăng nhập quản trị</h1>
              <p>Dùng email và mật khẩu quản trị để vào bảng điều khiển.</p>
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
              className="mt-5 space-y-4"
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
                <div className="login-field">
                  <Mail
                    className="login-field-icon"
                    size={18}
                    aria-hidden="true"
                  />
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
                </div>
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
                <div className="login-field">
                  <LockKeyhole
                    className="login-field-icon"
                    size={18}
                    aria-hidden="true"
                  />
                  <input
                    id="password"
                    type={visible ? "text" : "password"}
                    autoComplete="current-password"
                    className="input login-password"
                    placeholder="Nhập mật khẩu của bạn"
                    aria-invalid={!!errors.password}
                    aria-describedby={
                      errors.password ? "password-error" : undefined
                    }
                    {...register("password")}
                  />
                  <button
                    type="button"
                    className="login-password-toggle"
                    aria-label={visible ? "Ẩn mật khẩu" : "Hiện mật khẩu"}
                    aria-controls="password"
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
                className="login-submit"
              >
                Đăng nhập
                <ArrowRight
                  className="login-submit-arrow"
                  size={17}
                  aria-hidden="true"
                />
              </Button>
            </form>
          </section>
        </div>
      </div>
    </main>
  );
}
