import { Link, Route, Routes } from "react-router-dom";
import Layout from "./components/Layout";
import ProtectedRoute from "./components/ProtectedRoute";
import Login from "./pages/Login";
import Register from "./pages/Register";
import ForgotPassword from "./pages/ForgotPassword";
import ResetPassword from "./pages/ResetPassword";
import Jobs from "./pages/Jobs";
import JobDetail from "./pages/JobDetail";
import CandidateDashboard from "./pages/CandidateDashboard";
import RecruiterDashboard from "./pages/RecruiterDashboard";
import RecruiterJobs from "./pages/RecruiterJobs";
import JobForm from "./pages/JobForm";
import JobApplications from "./pages/JobApplications";
import AdminUsers from "./pages/AdminUsers";
import Companies, { CompanyDetail, CompanyDocuments } from "./pages/Companies";
import Chatbot from "./pages/Chatbot";

function NotFound() {
  return (
    <div className="card center">
      <h2>Page introuvable</h2>
      <p>
        <Link to="/">Retour à l'accueil</Link>
      </p>
    </div>
  );
}

export default function App() {
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route path="/" element={<Jobs />} />
        <Route path="/jobs/:id" element={<JobDetail />} />
        <Route path="/login" element={<Login />} />
        <Route path="/register" element={<Register />} />
        <Route path="/forgot-password" element={<ForgotPassword />} />
        <Route path="/reset-password" element={<ResetPassword />} />
        <Route path="/entreprises" element={<ProtectedRoute><Companies /></ProtectedRoute>} />
        <Route path="/entreprises/:id" element={<ProtectedRoute><CompanyDetail /></ProtectedRoute>} />
        <Route path="/chat" element={<ProtectedRoute><Chatbot /></ProtectedRoute>} />
        <Route path="/admin/documents/:id" element={<ProtectedRoute roles={["ADMIN"]}><CompanyDocuments /></ProtectedRoute>} />

        <Route
          path="/candidate"
          element={
            <ProtectedRoute roles={["CANDIDATE"]}>
              <CandidateDashboard />
            </ProtectedRoute>
          }
        />

        <Route
          path="/recruiter"
          element={
            <ProtectedRoute roles={["RECRUITER", "ADMIN"]}>
              <RecruiterDashboard />
            </ProtectedRoute>
          }
        />
        <Route
          path="/recruiter/jobs"
          element={
            <ProtectedRoute roles={["RECRUITER", "ADMIN"]}>
              <RecruiterJobs />
            </ProtectedRoute>
          }
        />
        <Route
          path="/recruiter/jobs/new"
          element={
            <ProtectedRoute roles={["RECRUITER", "ADMIN"]}>
              <JobForm />
            </ProtectedRoute>
          }
        />
        <Route
          path="/recruiter/jobs/:id/edit"
          element={
            <ProtectedRoute roles={["RECRUITER", "ADMIN"]}>
              <JobForm />
            </ProtectedRoute>
          }
        />
        <Route
          path="/recruiter/jobs/:id/applications"
          element={
            <ProtectedRoute roles={["RECRUITER", "ADMIN"]}>
              <JobApplications />
            </ProtectedRoute>
          }
        />

        <Route
          path="/admin/users"
          element={
            <ProtectedRoute roles={["ADMIN"]}>
              <AdminUsers />
            </ProtectedRoute>
          }
        />
        <Route path="*" element={<NotFound />} />
      </Route>
    </Routes>
  );
}
