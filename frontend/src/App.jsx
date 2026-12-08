import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './controllers/AuthContext';
import { ROLES } from './models/auth';
import { AppShell } from './views/AppShell';
import { BillingPage } from './views/BillingPage';
import { DashboardPage } from './views/DashboardPage';
import { LoginPage } from './views/LoginPage';
import { ModulePlaceholder } from './views/ModulePlaceholder';
import { PasswordResetPage } from './views/PasswordResetPage';
import { ProtectedRoute } from './views/ProtectedRoute';
import { SystemPage } from './views/SystemPage';

function RoleRoute({ roles, title }) {
  return (
    <ProtectedRoute allowedRoles={roles}>
      <ModulePlaceholder title={title} />
    </ProtectedRoute>
  );
}

export default function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/reset-password" element={<PasswordResetPage />} />
          <Route element={<ProtectedRoute />}>
            <Route element={<AppShell />}>
              <Route index element={<Navigate to="/dashboard" replace />} />
              <Route path="/dashboard" element={<DashboardPage />} />
              <Route
                path="/admissions"
                element={
                  <RoleRoute roles={[ROLES.ACCUEIL, ROLES.MEDECIN, ROLES.ADMIN]} title="Admissions" />
                }
              />
              <Route
                path="/planning"
                element={
                  <RoleRoute
                    roles={[ROLES.ACCUEIL, ROLES.MEDECIN, ROLES.INFIRMIER, ROLES.ADMIN]}
                    title="Planning"
                  />
                }
              />
              <Route
                path="/telemetry"
                element={
                  <RoleRoute roles={[ROLES.MEDECIN, ROLES.INFIRMIER, ROLES.ADMIN]} title="Télémétrie" />
                }
              />
              <Route
                path="/billing"
                                element={
                                  <ProtectedRoute allowedRoles={[ROLES.FACTURATION, ROLES.ADMIN]}>
                                    <BillingPage />
                                  </ProtectedRoute>
                                }
              />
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
      </AuthProvider>
    </BrowserRouter>
  );
}
