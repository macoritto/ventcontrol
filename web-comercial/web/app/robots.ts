import type { MetadataRoute } from "next";
import { sitio } from "@/lib/config";

export const dynamic = "force-dynamic";

export default function robots(): MetadataRoute.Robots {
  const s = sitio();
  return { rules: [{ userAgent: "*", allow: "/" }], sitemap: `${s.url}/sitemap.xml` };
}
