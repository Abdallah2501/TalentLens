export type Role = "ADMIN" | "RECRUITER" | "CANDIDATE";
export type JobStatus = "DRAFT" | "PUBLISHED" | "CLOSED";
export type ApplicationStatus =
  | "PENDING"
  | "IN_ANALYSIS"
  | "SHORTLISTED"
  | "HR_INTERVIEW"
  | "TECH_INTERVIEW"
  | "ACCEPTED"
  | "REJECTED";
export type AiStatus = "NOT_ANALYZED" | "PROCESSING" | "DONE" | "FAILED";

export interface User {
  id: number;
  fullName: string;
  email: string;
  role: Role;
  enabled: boolean;
  companyId: number | null;
}

export interface AuthResponse {
  token: string;
  user: User;
}

export interface Job {
  id: number;
  title: string;
  description: string;
  requiredSkills: string[];
  minExperienceYears: number;
  location: string | null;
  contractType: string | null;
  status: JobStatus;
  recruiterName: string;
  createdAt: string;
  publishedAt: string | null;
  closedAt: string | null;
  applicationsCount: number | null;
  companyId: number | null;
  companyName: string | null;
}

export interface JobSearchFilters {
  q: string;
  location: string;
  contractType: string;
  maxExperience: string;
  skill: string;
}

export interface PageResult<T> {
  content: T[];
  totalPages: number;
  totalElements: number;
  number: number;
  size: number;
}

export interface JobRequest {
  title: string;
  description: string;
  requiredSkills: string[];
  minExperienceYears: number;
  location: string;
  contractType: string;
  companyId?: number | null;
}

export interface HistoryEntry {
  status: ApplicationStatus;
  statusLabel: string;
  comment: string | null;
  changedAt: string;
}

export interface Evidence {
  requirement: string;
  passage: string;
  similarity: number;
}

/** Réponse brute du service IA (snake_case), renvoyée au recruteur uniquement. */
export interface MatchDetails {
  score: number;
  breakdown: { skills: number; semantic: number; experience: number | null };
  matched_skills: string[];
  missing_skills: string[];
  evidence: Evidence[];
  explanation: string;
}

export interface Application {
  id: number;
  jobId: number;
  jobTitle: string;
  jobLocation: string | null;
  candidateId: number;
  candidateName: string;
  candidateEmail: string;
  status: ApplicationStatus;
  statusLabel: string;
  aiStatus: AiStatus | null;
  matchScore: number | null;
  matchExplanation: string | null;
  matchDetails: MatchDetails | null;
  appliedAt: string;
  updatedAt: string;
  resumeName: string;
  history: HistoryEntry[];
}

export interface AppNotification {
  id: number;
  message: string;
  applicationId: number | null;
  seen: boolean;
  createdAt: string;
}

export interface Interview {
  id: number;
  applicationId: number;
  jobTitle: string;
  scheduledAt: string;
  type: "HR" | "TECHNICAL";
  locationOrLink: string;
  cancelled: boolean;
}

export interface RecruiterStats {
  totalJobs: number;
  publishedJobs: number;
  totalApplications: number;
  shortlisted: number;
  accepted: number;
  rejected: number;
  hireRatePercent: number;
  avgHiringDays: number | null;
  applicationsByStatus: Record<string, number>;
}

export interface ProfileExperience {
  id?: number;
  position: string;
  company: string | null;
  description: string | null;
  startDate: string | null;
  endDate: string | null;
  current: boolean;
}
export interface ProfileDiploma {
  id?: number;
  title: string;
  institution: string | null;
  field: string | null;
  level: string | null;
  graduationYear: number | null;
}
export interface ProfileTraining {
  id?: number;
  title: string;
  provider: string | null;
  description: string | null;
  startDate: string | null;
  endDate: string | null;
}
export interface ProfileCompetency {
  id?: number;
  name: string;
  level: string | null;
}
export interface CandidateProfile {
  id: number;
  experiences: ProfileExperience[];
  diplomas: ProfileDiploma[];
  trainings: ProfileTraining[];
  competencies: ProfileCompetency[];
  extractedAt: string | null;
}
export type CandidateProfileRequest = Omit<CandidateProfile, "id" | "extractedAt">;

export const STATUS_LABELS: Record<ApplicationStatus, string> = {
  PENDING: "En attente",
  IN_ANALYSIS: "En cours d'analyse",
  SHORTLISTED: "Présélectionné",
  HR_INTERVIEW: "Entretien RH",
  TECH_INTERVIEW: "Entretien technique",
  ACCEPTED: "Accepté",
  REJECTED: "Refusé",
};

export const ALL_STATUSES = Object.keys(STATUS_LABELS) as ApplicationStatus[];

/** Étapes du parcours (hors refus). */
export const PIPELINE: ApplicationStatus[] = [
  "PENDING",
  "IN_ANALYSIS",
  "SHORTLISTED",
  "HR_INTERVIEW",
  "TECH_INTERVIEW",
  "ACCEPTED",
];

export const JOB_STATUS_LABELS: Record<JobStatus, string> = {
  DRAFT: "Brouillon",
  PUBLISHED: "Publiée",
  CLOSED: "Clôturée",
};

export const CONTRACT_TYPES = ["CDI", "CDD", "Stage", "Stage PFE", "Alternance", "Freelance"];
