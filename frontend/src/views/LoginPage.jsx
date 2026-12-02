import { useState } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../controllers/AuthContext';
import { Icon } from './Icon';
import { LoginGeometry } from './LoginGeometry';
import MedGridSerpentLogo from './MedGridSerpentLogo';
import { ProblemAlert } from './ProblemAlert';

export function LoginPage() {
  const { login, isAuthenticated, sessionError, clearSessionError } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  if (isAuthenticated) {
    return <Navigate to="/" replace />;
  }

  const submit = async (event) => {
    event.preventDefault();
    clearSessionError();
    setError(null);
    setIsSubmitting(true);
    try {
      await login(username, password);
      navigate(location.state?.from?.pathname || '/', { replace: true });
    } catch (reason) {
      setError(
        reason?.problem
          ? reason.problem
          : {
              type: 'about:blank',
              title: 'Connexion impossible',
              detail: 'Une erreur inattendue est survenue. Veuillez réessayer.',
              status: 500,
            },
      );
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <main className="login-page">
      <LoginGeometry />
      <section className="login-panel">
        <div className="brand login-brand">
          <MedGridSerpentLogo className="brand-logo" />
          <span>MedGrid</span>
        </div>
        <p className="eyebrow">ACCÈS AUX ESPACES DE SOINS</p>
        <h1>Connexion</h1>
        <p className="login-intro">
          Accédez à Admissions, Planning, Télémétrie et Facturation selon votre rôle.
        </p>
        <ProblemAlert error={error || sessionError} />
        <form onSubmit={submit} className="login-form">
          <label htmlFor="username">Identifiant</label>
          <div className="input-with-icon">
            <Icon name="user" className="input-icon" />
            <input
              id="username"
              autoComplete="username"
              value={username}
              onChange={(event) => setUsername(event.target.value)}
              placeholder="Nom d’utilisateur ou e-mail"
              required
            />
          </div>
          <label htmlFor="password">Mot de passe</label>
          <div className="input-with-icon password-input">
            <Icon name="key" className="input-icon" />
            <input
              id="password"
              type={showPassword ? 'text' : 'password'}
              autoComplete="current-password"
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              required
            />
            <button
              className="password-toggle"
              type="button"
              aria-label={showPassword ? 'Masquer le mot de passe' : 'Afficher le mot de passe'}
              aria-pressed={showPassword}
              onClick={() => setShowPassword((visible) => !visible)}
            >
              <Icon name={showPassword ? 'eyeOff' : 'eye'} size={18} />
            </button>
          </div>
          <button className="button button-primary login-submit" type="submit" disabled={isSubmitting}>
            {isSubmitting ? 'Connexion…' : 'Se connecter'}
          </button>
        </form>
        <p className="login-footnote"><Icon name="shield" size={14} /> Accès réservé au personnel autorisé.</p>
      </section>
    </main>
  );
}
