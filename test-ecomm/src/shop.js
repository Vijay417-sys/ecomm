import React, { createContext, useEffect, useState } from "react";
import axios from "axios";
export const send1 = createContext(null);
axios.defaults.baseURL = import.meta.env.VITE_API_URL || "";
axios.interceptors.response.use(
  (response) => {
    const contentType = response.headers["content-type"] || "";

    if (
      response.config.url?.startsWith("/api/") &&
      contentType.includes("text/html")
    ) {
      return Promise.reject(
        new Error("Backend API unavailable")
      );
    }

    return response;
  },
  (error) => Promise.reject(error)
);
axios.interceptors.request.use((c) => {
  const token = sessionStorage.accessToken;
  if (token && !c.headers.Authorization && !c.url.startsWith("/api/auth/"))
    c.headers.Authorization = "Bearer " + token;
  return c;
});
export function imageUrl(value) {
  if (!value) return "";
  if (value.startsWith("http")) return value;

  const base = (import.meta.env.BASE_URL || "/").replace(/\/$/, "");
  const path = value.startsWith("/") ? value : `/${value}`;

  // Catalog images use /images/ and Spring Boot uploads use /api/images/.
  return `${base}${path}`;
}
export function useData(path) {
  const { version } = React.useContext(send1);
  const [result, set] = useState({});
  useEffect(() => {
    let active = true;
    if (path)
      axios
        .get("/api/" + path)
        .then((r) => {
          if (active) set({ path, data: r.data });
        })
        .catch(() => {
          if (active) set({ path, error: true });
        });
    return () => {
      active = false;
    };
  }, [path, version]);
  return result.path === path ? result : {};
}
