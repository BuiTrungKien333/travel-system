"use client";
import Link from "next/link";
import { usePathname } from "next/navigation";
import {
  ChevronRight,
  Database,
  LayoutDashboard,
  LogOut,
  MapPin,
  Users,
} from "lucide-react";
import type { AdminSession } from "@/lib/contracts";
import { errorMessage } from "@/lib/errors";
import { useSignOut } from "@/features/auth/api";
import { Brand, Button, Banner } from "./ui";
import "./console.css";

export function AdminShell({
  session,
  children,
}: {
  session: AdminSession;
  children: React.ReactNode;
}) {
  const logout = useSignOut();
  const path = usePathname();
  const menu = [
    { href: "/dashboard", label: "Dashboard", icon: LayoutDashboard },
    { href: "/users", label: "Quản lý user", icon: Users },
    { href: "/places", label: "Quản lý địa điểm", icon: MapPin },
    { href: "/knowledge", label: "Quản lý kho tri thức AI", icon: Database },
  ];
  const current = menu.find((m) => path.endsWith(m.href)) ?? menu[0];

  return (
    <div className="console-shell">
      <a
        href="#main-content"
        className="sr-only focus:not-sr-only focus:fixed focus:left-3 focus:top-3 focus:z-50 focus:bg-white focus:p-3"
      >
        Chuyển đến nội dung chính
      </a>
      <aside className="console-sidebar">
        <Link
          href="/dashboard"
          className="console-brand"
          aria-label="WeGo Admin - dashboard"
        >
          <Brand light />
        </Link>
        <nav aria-label="Điều hướng quản trị" className="console-navigation">
          {menu.map((item) => (
            <Link
              key={item.href}
              href={item.href}
              aria-current={current.href === item.href ? "page" : undefined}
              className="console-nav-link"
            >
              <item.icon size={18} aria-hidden="true" />
              <span>{item.label}</span>
              <ChevronRight
                className="console-nav-arrow"
                size={15}
                aria-hidden="true"
              />
            </Link>
          ))}
        </nav>
      </aside>
      <header className="console-topbar">
        <p className="console-location">
          <span>Quản trị</span>
          <ChevronRight size={14} aria-hidden="true" />
          <span>{current.label}</span>
        </p>
        <div className="console-account">
          <span className="console-avatar" aria-hidden="true">
            {session.fullName.trim().slice(0, 1).toUpperCase()}
          </span>
          <div className="console-account-details">
            <p>{session.fullName}</p>
            <span>{session.email}</span>
          </div>
          <Button
            variant="secondary"
            busy={logout.isPending}
            onClick={() => {
              logout.mutate();
            }}
            aria-label="Đăng xuất"
          >
            <LogOut size={16} aria-hidden="true" />
            <span className="hidden sm:inline">Đăng xuất</span>
          </Button>
        </div>
      </header>
      {logout.isError ? (
        <div className="px-6 pt-5 lg:px-10">
          <Banner error>{errorMessage(logout.error)}</Banner>
        </div>
      ) : null}
      <main id="main-content" className="console-main">
        {children}
      </main>
    </div>
  );
}
