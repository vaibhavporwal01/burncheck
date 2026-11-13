import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "BurnCheck",
  description: "Find what is burning your AWS credits, and how to fix it.",
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="en">
      <body>{children}</body>
    </html>
  );
}
