import type {
  Application,
  ApplicationStatus,
  AppNotification,
  AuthResponse,
  CandidateProfile,
  CandidateProfileRequest,
  Job,
  JobRequest,
  JobSearchFilters,
  Interview,
  RecruiterStats,
  Role,
  User,
  PageResult,
} from "./types";

const BASE = (import.meta.env.VITE_API_URL as string | undefined) ?? "http://localhost:8080";

export class ApiError extends Error {
  status: number;
  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

let token: string | null = localStorage.getItem("token");
let onUnauthorized: (() => void) | null = null;

export const getToken = () => token;

export function setToken(t: string | null) {
  token = t;
  if (t) localStorage.setItem("token", t);
  else localStorage.removeItem("token");
}

export function setUnauthorizedHandler(fn: (() => void) | null) {
  onUnauthorized = fn;
}

interface RequestOptions {
  method?: string;
  json?: unknown;
  form?: FormData;
}

export async function rawFetch(path: string, opts: RequestOptions = {}): Promise<Response> {
  const headers: Record<string, string> = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  let body: BodyInit | undefined;
  if (opts.json !== undefined) {
    headers["Content-Type"] = "application/json";
    body = JSON.stringify(opts.json);
  } else if (opts.form) {
    body = opts.form;
  }
  let res: Response;
  try {
    res = await fetch(BASE + path, { method: opts.method ?? "GET", headers, body });
  } catch {
    throw new ApiError(0, "Serveur injoignable. Vérifiez que le backend est démarré.");
  }
  if (!res.ok) {
    let message = `Erreur ${res.status}`;
    try {
      const data = await res.json();
      if (data && typeof data.message === "string") message = data.message;
    } catch {
      /* corps non JSON */
    }
    if (res.status === 401 && token && onUnauthorized) onUnauthorized();
    throw new ApiError(res.status, message);
  }
  return res;
}

export async function request<T>(path: string, opts: RequestOptions = {}): Promise<T> {
  const res = await rawFetch(path, opts);
  const text = await res.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

export const api = {
  // ----- Auth -----
  login: (email: string, password: string) =>
    request<AuthResponse>("/api/auth/login", { method: "POST", json: { email, password } }),
  register: (fullName: string, email: string, password: string) =>
    request<AuthResponse>("/api/auth/register", { method: "POST", json: { fullName, email, password } }),
  me: () => request<User>("/api/auth/me"),
  forgotPassword: (email: string) =>
    request<{ message: string }>("/api/auth/forgot-password", { method: "POST", json: { email } }),
  resetPassword: (tokenValue: string, newPassword: string) =>
    request<{ message: string }>("/api/auth/reset-password", {
      method: "POST",
      json: { token: tokenValue, newPassword },
    }),

  // ----- Offres publiques -----
  searchJobs: (filters: JobSearchFilters, page = 0) => {
    const p = new URLSearchParams();
    if (filters.q.trim()) p.set("q", filters.q.trim());
    if (filters.location.trim()) p.set("location", filters.location.trim());
    if (filters.contractType) p.set("contractType", filters.contractType);
    if (filters.maxExperience !== "") p.set("maxExperience", filters.maxExperience);
    if (filters.skill.trim()) p.set("skill", filters.skill.trim());
    p.set("page", String(page));
    p.set("size", "12");
    const qs = p.toString();
    return request<PageResult<Job>>("/api/jobs" + (qs ? `?${qs}` : ""));
  },
  getJob: (id: number) => request<Job>(`/api/jobs/${id}`),

  // ----- Candidat -----
  apply: (jobId: number, file: File, coverLetter: string) => {
    const form = new FormData();
    form.append("file", file);
    if (coverLetter.trim()) form.append("coverLetter", coverLetter.trim());
    return request<Application>(`/api/jobs/${jobId}/apply`, { method: "POST", form });
  },
  myApplications: () => request<Application[]>("/api/candidate/applications"),
  candidateProfile: () => request<CandidateProfile>("/api/candidate/profile"),
  updateCandidateProfile: (profile: CandidateProfileRequest) =>
    request<CandidateProfile>("/api/candidate/profile", { method: "PUT", json: profile }),
  myInterviews: () => request<Interview[]>("/api/candidate/interviews"),
  planInterview: (applicationId: number, scheduledAt: string, type: Interview["type"], locationOrLink: string) =>
    request<Interview>(`/api/applications/${applicationId}/interviews`, { method: "POST", json: { scheduledAt, type, locationOrLink } }),
  updateInterview: (id: number, scheduledAt: string, type: Interview["type"], locationOrLink: string) =>
    request<Interview>(`/api/interviews/${id}`, { method: "PUT", json: { scheduledAt, type, locationOrLink } }),
  cancelInterview: (id: number) => rawFetch(`/api/interviews/${id}`, { method: "DELETE" }),

  // ----- Recruteur -----
  recruiterJobs: () => request<Job[]>("/api/recruiter/jobs"),
  recruiterJob: (id: number) => request<Job>(`/api/recruiter/jobs/${id}`),
  createJob: (j: JobRequest) => request<Job>("/api/recruiter/jobs", { method: "POST", json: j }),
  updateJob: (id: number, j: JobRequest) =>
    request<Job>(`/api/recruiter/jobs/${id}`, { method: "PUT", json: j }),
  publishJob: (id: number) => request<Job>(`/api/recruiter/jobs/${id}/publish`, { method: "POST" }),
  closeJob: (id: number) => request<Job>(`/api/recruiter/jobs/${id}/close`, { method: "POST" }),
  jobApplications: (id: number, minScore?: number, page = 0) =>
    request<PageResult<Application>>(
      `/api/recruiter/jobs/${id}/applications?size=20&page=${page}` + (minScore ? `&minScore=${minScore}` : ""),
    ),
  analyzeAll: (id: number) =>
    request<{ queued: number }>(`/api/recruiter/jobs/${id}/analyze-all`, { method: "POST" }),
  updateStatus: (id: number, status: ApplicationStatus, comment?: string) =>
    request<Application>(`/api/applications/${id}/status`, {
      method: "PATCH",
      json: { status, comment: comment || null },
    }),
  analyze: (id: number) =>
    request<{ message: string }>(`/api/applications/${id}/analyze`, { method: "POST" }),
  stats: () => request<RecruiterStats>("/api/recruiter/stats"),

  // ----- CV (avec en-tête d'authentification) -----
  async openResume(applicationId: number) {
    const res = await rawFetch(`/api/applications/${applicationId}/resume`);
    const blob = await res.blob();
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.target = "_blank";
    a.rel = "noopener";
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 60_000);
  },

  // ----- Notifications -----
  notifications: () => request<AppNotification[]>("/api/notifications"),
  markNotificationRead: (id: number) =>
    request<AppNotification>(`/api/notifications/${id}/read`, { method: "POST" }),

  // ----- Admin -----
  users: () => request<User[]>("/api/admin/users"),
  createUser: (fullName: string, email: string, password: string, role: Role) =>
    request<User>("/api/admin/users", { method: "POST", json: { fullName, email, password, role } }),
  setUserEnabled: (id: number, value: boolean) =>
    request<User>(`/api/admin/users/${id}/enabled?value=${value}`, { method: "PATCH" }),
};

export function errorMessage(e: unknown): string {
  return e instanceof Error ? e.message : "Une erreur est survenue";
}
