import type { ReactNode } from "react";

function inline(text: string): ReactNode[] {
  return text.split(/(\*\*[^*]+\*\*|`[^`]+`|\[[^\]]+\]\(https?:\/\/[^\s)]+\))/g).map((part, i) => {
    if (part.startsWith("**") && part.endsWith("**")) return <strong key={i}>{part.slice(2, -2)}</strong>;
    if (part.startsWith("`") && part.endsWith("`")) return <code key={i}>{part.slice(1, -1)}</code>;
    const link = part.match(/^\[([^\]]+)\]\((https?:\/\/[^\s)]+)\)$/);
    if (link) return <a key={i} href={link[2]} target="_blank" rel="noopener noreferrer">{link[1]}</a>;
    return part;
  });
}

export default function ChatMarkdown({ text }: { text: string }) {
  const lines = text.split("\n");
  const blocks: ReactNode[] = [];
  for (let i = 0; i < lines.length;) {
    const line = lines[i].trim();
    if (!line) { i++; continue; }
    if (/^#{1,6}\s/.test(line)) {
      blocks.push(<h4 key={i}>{inline(line.replace(/^#{1,6}\s+/, ""))}</h4>); i++; continue;
    }
    if (line.includes("|") && i + 1 < lines.length && /^\s*\|?[\s:|-]+\|?\s*$/.test(lines[i+1])) {
      const cells = (s: string) => s.trim().replace(/^\||\|$/g, "").split("|").map(c => c.trim());
      const headers = cells(line); const rows: string[][] = []; const start = i; i += 2;
      while (i < lines.length && lines[i].includes("|")) { rows.push(cells(lines[i])); i++; }
      blocks.push(<div className="table-wrap" key={start}><table><thead><tr>{headers.map((h,k) => <th key={k}>{inline(h)}</th>)}</tr></thead>
        <tbody>{rows.map((r,k) => <tr key={k}>{r.map((v,j) => <td key={j}>{inline(v)}</td>)}</tr>)}</tbody></table></div>);
      continue;
    }
    if (/^(?:[-*•]|\d+\.)\s/.test(line)) {
      const start = i; const items: string[] = [];
      while (i < lines.length && /^(?:[-*•]|\d+\.)\s/.test(lines[i].trim())) {
        items.push(lines[i].trim().replace(/^(?:[-*•]|\d+\.)\s+/, "")); i++;
      }
      const Tag = /^\d+\./.test(line) ? "ol" : "ul";
      blocks.push(<Tag key={start}>{items.map((s,k) => <li key={k}>{inline(s)}</li>)}</Tag>); continue;
    }
    blocks.push(<p key={i}>{inline(line)}</p>); i++;
  }
  return <div className="chat-markdown">{blocks}</div>;
}

