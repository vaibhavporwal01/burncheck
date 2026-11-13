"use client";

import { useRouter } from "next/navigation";
import { useEffect } from "react";
import { useMe } from "@/lib/api/hooks";

/** A signed-in user with no AWS account linked yet goes to Connect AWS first. */
export function RequireLink() {
  const router = useRouter();
  const me = useMe();
  const noLinks = me.data !== undefined && me.data.links.length === 0;
  useEffect(() => {
    if (noLinks) router.replace("/connect");
  }, [noLinks, router]);
  return null;
}
