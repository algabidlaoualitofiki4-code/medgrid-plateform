import { lazy, Suspense } from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './controllers/AuthContext';
import { ROLES } from './models/auth';
import { AppErrorBoundary } from './shared/ui/AppErrorBoundary';
import { AppShell } from './views/AppShell';
import { BillingPage } from './views/BillingPage';
import { DashboardPage } from './views/DashboardPage';
import { LoginPage } from './views/LoginPage';
import { PasswordResetPage } from './views/PasswordResetPage';
import { ProtectedRoute } from './views/ProtectedRoute';
import { SystemPage } from './views/SystemPage';
const AdmissionsPage = lazy(() => import('./features/admissions/view/AdmissionsPage').then((module) => ({ default: module.AdmissionsPage })));
const PlanningPage = lazy(() => import('./features/planning/view/PlanningPage').then((module) => ({ default: module.PlanningPage })));
const TelemetryPage = lazy(() => import('./features/telemetry/view/TelemetryPage').then((module) => ({ default: module.TelemetryPage })));
const AlertsPage = lazy(() => import('./features/alerts/view/AlertsPage').then((module) => ({ default: module.AlertsPage })));
const SimulatorPage = lazy(() => import('./features/simulator/view/SimulatorPage').then((module) => ({ default: module.SimulatorPage })));
const InsurancePage = lazy(() => import('./features/insurance/view/InsurancePage').then((module) => ({ default: module.InsurancePage })));
const AuditPage = lazy(() => import('./features/audit/view/AuditPage').then((module) => ({ default: module.AuditPage })));

function PageFallback() {
  return <div className="async-loading" role="status">Chargement du module…</div>;
}

function PageRoute({ roles, children }) {
  return (
    <ProtectedRoute allowedRoles={roles}>
      <AppErrorBoundary>
        <Suspense fallback={<PageFallback />}>{children}</Suspense>
      </AppErrorBoundary>
    </ProtectedRoute>
  );
}

export default function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <AppErrorBoundary>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/reset-password" element={<PasswordResetPage />} />
          <Route element={<ProtectedRoute />}>
            <Route element={<AppShell />}>
              <Route index element={<Navigate to="/dashboard" replace />} />
              <Route path="/dashboard" element={<DashboardPage />} />
              <Route
                path="/admissions"
                element={<PageRoute roles={[ROLES.ACCUEIL, ROLES.MEDECIN, ROLES.ADMIN]}><AdmissionsPage /></PageRoute>}
              />
              <Route
                path="/planning"
                element={<PageRoute roles={[ROLES.ACCUEIL, ROLES.MEDECIN, ROLES.INFIRMIER, ROLES.ADMIN]}><PlanningPage /></PageRoute>}
              />
              <Route
                path="/telemetry"
                element={<PageRoute roles={[ROLES.MEDECIN, ROLES.INFIRMIER, ROLES.ADMIN]}><TelemetryPage /></PageRoute>}
              />
              <Route path="/alerts" element={<PageRoute roles={[ROLES.MEDECIN, ROLES.INFIRMIER, ROLES.ADMIN]}><AlertsPage /></PageRoute>} />
              <Route path="/simulator" element={<PageRoute roles={[ROLES.ADMIN]}><SimulatorPage /></PageRoute>} />
              <Route path="/insurance" element={<PageRoute roles={[ROLES.FACTURATION, ROLES.ADMIN]}><InsurancePage /></PageRoute>} />
              <Route
                path="/billing"
                element={
                  <ProtectedRoute allowedRoles={[ROLES.FACTURATION, ROLES.ADMIN]}>
                    <BillingPage />
                  </ProtectedRoute>
                }
              />
              <Route path="/audit" element={<PageRoute roles={[ROLES.ADMIN]}><AuditPage /></PageRoute>} />
              <Route
                path="/system"
                element={
                  <ProtectedRoute allowedRoles={[ROLES.ADMIN]}>
                    <SystemPage />
                  </ProtectedRoute>
                }
              />
            </Route>
          </Route>
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
        </AppErrorBoundary>
      </AuthProvider>
    </BrowserRouter>
  );
}