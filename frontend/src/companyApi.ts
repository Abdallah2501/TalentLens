import { rawFetch, request } from "./api";

export interface Company {
  id: number; name: string; description: string | null; sector: string | null; address: string | null;
  city: string | null; country: string | null; website: string | null; logo: string | null;
  contactEmail: string | null; phone: string | null; createdAt: string;
}
export type CompanyRequest = Omit<Company, "id" | "createdAt">;
export interface CompanyDocument {
  id: number; companyId: number; name: string; fileType: string; sizeBytes: number; sha256: string;
  status: "EN_ATTENTE" | "EN_COURS" | "INDEXE" | "ERREUR"; publicAccess: boolean; version: number;
  importedAt: string; updatedAt: string; errorMessage: string | null;
}
export interface Conversation { id: number; title: string; companyId: number | null; offerId: number | null; createdAt: string; updatedAt: string }
export type ChatMode = "AUTO" | "DOCUMENTS" | "OFFRES" | "GENERAL";
export interface ChatSource { label: string; type: "DOCUMENT" | "OFFER"; id: number; name: string; page: number | null; version: number | null }
export interface ChatMessage { id: number; content: string; messageType: "USER" | "ASSISTANT"; mode: ChatMode; createdAt: string; sources: ChatSource[] }

function upload(file: File, publicAccess: boolean) {
  const form = new FormData();
  form.append("file", file);
  form.append("publicAccess", String(publicAccess));
  return form;
}
export const companyApi = {
  list: () => request<Company[]>("/api/entreprises"),
  get: (id: number) => request<Company>(`/api/entreprises/${id}`),
  mine: () => request<Company>("/api/recruiter/entreprise"),
  save: (data: CompanyRequest, id?: number) => request<Company>(id ? `/api/admin/entreprises/${id}` : "/api/admin/entreprises",
    { method: id ? "PUT" : "POST", json: data }),
  remove: (id: number) => rawFetch(`/api/admin/entreprises/${id}`, { method: "DELETE" }),
  recruiters: (id: number) => request<import("./types").User[]>(`/api/admin/entreprises/${id}/recruteurs`),
  assign: (id: number, user: number) => rawFetch(`/api/admin/entreprises/${id}/recruteurs/${user}`, { method: "PUT" }),
  documents: (id: number) => request<CompanyDocument[]>(`/api/admin/entreprises/${id}/documents`),
  upload: (id: number, file: File, visible: boolean) => request<CompanyDocument>(`/api/admin/entreprises/${id}/documents`, { method: "POST", form: upload(file, visible) }),
  replace: (id: number, file: File, visible: boolean) => request<CompanyDocument>(`/api/admin/documents/${id}`, { method: "PUT", form: upload(file, visible) }),
  deleteDocument: (id: number) => rawFetch(`/api/admin/documents/${id}`, { method: "DELETE" }),
  reindex: (id: number) => request<CompanyDocument>(`/api/admin/documents/${id}/reindexer`, { method: "POST" }),
  conversations: () => request<Conversation[]>("/api/chat/conversations"),
  createConversation: (companyId: number | null, offerId: number | null = null) => request<Conversation>("/api/chat/conversations", { method: "POST", json: { companyId, offerId } }),
  renameConversation: (id: number, title: string) => request<Conversation>(`/api/chat/conversations/${id}`, { method: "PATCH", json: { title } }),
  deleteConversation: (id: number) => rawFetch(`/api/chat/conversations/${id}`, { method: "DELETE" }),
  messages: (id: number) => request<ChatMessage[]>(`/api/chat/conversations/${id}/messages`),
  ask: (id: number, question: string, mode: ChatMode) => request<ChatMessage>(`/api/chat/conversations/${id}/messages`, { method: "POST", json: { question, mode } }),
  async openDocument(id: number, name: string) {
    const res = await rawFetch(`/api/chat/documents/${id}/file`);
    const url = URL.createObjectURL(await res.blob());
    const a = document.createElement("a"); a.href = url; a.download = name; a.click();
    setTimeout(() => URL.revokeObjectURL(url), 60000);
  },
};

