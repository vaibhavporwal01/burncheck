import type { Metadata } from "next";
import { ConnectScreen } from "@/components/connect/connect-screen";

export const metadata: Metadata = { title: "Connect AWS" };

export default function ConnectPage() {
  return <ConnectScreen />;
}
