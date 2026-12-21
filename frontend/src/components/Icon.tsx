import type { SVGProps } from "react";

export type IconName = "target" | "bell" | "file" | "refresh" | "close" | "search" | "arrow-up-right" | "chevron-down" | "check";

const paths: Record<IconName, string> = {
  target: "M12 2v4m0 12v4m10-10h-4M6 12H2m17.07-7.07-2.83 2.83M7.76 16.24l-2.83 2.83m14.14 0-2.83-2.83M7.76 7.76 4.93 4.93 M16 12a4 4 0 1 1-8 0 4 4 0 0 1 8 0Z",
  bell: "M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9m-8 12a2 2 0 0 0 4 0",
  file: "M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8Zm0 0v6h6M8 15h8m-8 4h8",
  refresh: "M20 7v5h-5M4 17v-5h5m11-1a8 8 0 0 0-14-5L4 8m0 4a8 8 0 0 0 14 5l2-2",
  close: "m18 6-12 12M6 6l12 12",
  search: "m20 20-4.5-4.5M18 10.5a7.5 7.5 0 1 1-15 0 7.5 7.5 0 0 1 15 0Z",
  "arrow-up-right": "M7 17 17 7M7 7h10v10",
  "chevron-down": "m6 9 6 6 6-6",
  check: "m5 12 4 4L19 6",
};

export default function Icon({ name, ...props }: SVGProps<SVGSVGElement> & { name: IconName }) {
  return (
    <svg className="ui-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8"
      strokeLinecap="round" strokeLinejoin="round" aria-hidden="true" focusable="false" {...props}>
      <path d={paths[name]} />
    </svg>
  );
}
