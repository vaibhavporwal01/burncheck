import type { MetadataRoute } from "next";

export default function manifest(): MetadataRoute.Manifest {
  return {
    name: "BurnCheck",
    short_name: "BurnCheck",
    description: "Find what is burning your AWS credits, and how to fix it.",
    start_url: "/app",
    display: "standalone",
    // bg/canvas and bg/surface (dark) from docs/DESIGN.md. Manifests need literal colors.
    background_color: "#0F141A",
    theme_color: "#161D26",
    icons: [
      { src: "/icon-192.png", sizes: "192x192", type: "image/png" },
      { src: "/icon-512.png", sizes: "512x512", type: "image/png" },
      { src: "/favicon.svg", sizes: "any", type: "image/svg+xml" },
    ],
  };
}
