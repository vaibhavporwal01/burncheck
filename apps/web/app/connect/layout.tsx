import { Suspense } from "react";
import { AuthGate } from "@/components/auth/auth-gate";
import { DataProviders } from "@/components/shell/data-providers";

/** Onboarding (Connect AWS, first scan): signed-in only, on the mock API until prompt 14. */
export default function ConnectLayout({ children }: LayoutProps<"/connect">) {
  return (
    <Suspense>
      <AuthGate>
        <DataProviders>{children}</DataProviders>
      </AuthGate>
    </Suspense>
  );
}
