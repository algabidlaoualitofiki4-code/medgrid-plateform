import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './controllers/AuthContext';
import { ROLES } from './models/auth';
import { AppShell } from './views/AppShell';
import { LoginPage } from './views/LoginPage';
import { ModulePlaceholder } from './views/ModulePlaceholder';
import { ProtectedRoute } from './views/ProtectedRoute';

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
          <Route element={<ProtectedRoute />}>
            <Route element={<AppShell />}>
              <Route index element={<Navigate to="/admissions" replace />} />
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
                element={<RoleRoute roles={[ROLES.FACTURATION, ROLES.ADMIN]} title="Facturation" />}
              />
              <Route
                path="/system"
                element={<RoleRoute roles={[ROLES.ADMIN]} title="Santé du système" />}
              />
            </Route>
          </Route>
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  );
}
