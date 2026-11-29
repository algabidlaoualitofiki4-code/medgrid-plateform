import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from '../controllers/AuthContext';

export function ProtectedRoute({ allowedRoles, children }) {
  const { isAuthenticated, isLoading, hasRole } = useAuth();
  const location = useLocation();

  if (isLoading) {
    return (
      <main className="loading-screen" aria-live="polite">
        Vérification de votre session…
      </main>
    );
  }
  if (!isAuthenticated) {
    return <Navigate to="/login" replace state={{ from: location }} />;
  }
  if (allowedRoles && !hasRole(...allowedRoles)) {
    return (
      <main className="access-denied" role="alert">
        <p className="eyebrow">Erreur 403</p>
        <h1>Accès refusé</h1>
        <p>Votre rôle ne vous permet pas d’accéder à cette fonctionnalité.</p>
      </main>
    );
  }
  return children ? <>{children}</> : <Outlet />;
}
