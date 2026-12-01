import type { ReactNode } from "react";
import type { LucideIcon } from "lucide-react";

export function ConsolePageHeader({
  icon: Icon,
  title,
  description,
  children,
}: {
  icon: LucideIcon;
  title: string;
  description: string;
  children: ReactNode;
}) {
  return (
    <header className="console-page-header">
      <div className="console-page-heading">
        <span className="console-page-icon" aria-hidden="true">
          <Icon size={24} strokeWidth={1.8} />
        </span>
        <div>
          <h1>{title}</h1>
          <p>{description}</p>
        </div>
      </div>
      <div className="console-page-actions">{children}</div>
    </header>
  );
}
