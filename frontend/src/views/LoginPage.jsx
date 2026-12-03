import { useState } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../controllers/AuthContext';
import { requestPasswordReset } from '../controllers/passwordController';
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
  const [email, setEmail] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [isRecovering, setIsRecovering] = useState(false);
  const [recoverySent, setRecoverySent] = useState(false);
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

  const submitRecovery = async (event) => {
    event.preventDefault();
    setError(null);
    setRecoverySent(false);
    setIsSubmitting(true);
    try {
      await requestPasswordReset(email.trim());
      setRecoverySent(true);
    } catch (reason) {
      setError(reason?.problem || {
        title: 'Demande impossible',
        detail: 'La demande n’a pas pu être traitée. Réessayez dans quelques instants.',
      });
    } finally {
      setIsSubmitting(false);
    }
  };

  const returnToLogin = () => {
    setIsRecovering(false);
    setRecoverySent(false);
    setError(null);
  };

  return (
    <main className="login-page">
      <LoginGeometry />
      <div className="login-layout">
        <section className="login-panel">
          <div className="brand login-brand">
            <MedGridSerpentLogo className="brand-logo" />
            <span>MedGrid</span>
          </div>
          <h1>{isRecovering ? 'Réinitialiser le mot de passe' : 'Se connecter'}</h1>
          <ProblemAlert error={error || sessionError} />
          {isRecovering ? (
            recoverySent ? (
              <div className="login-recovery-result" role="status">
                <Icon name="mail" size={22} />
                <p>
                  Si un compte actif correspond à cette adresse, les instructions de réinitialisation
                  seront envoyées.
                </p>
                <button className="login-recovery-link" type="button" onClick={returnToLogin}>
                  Retour à « Se connecter »
                </button>
              </div>
            ) : (
              <form onSubmit={submitRecovery} className="login-form">
                <label htmlFor="recovery-email">Adresse e-mail</label>
                <div className="input-with-icon">
                  <Icon name="mail" className="input-icon" />
                  <input
                    id="recovery-email"
                    type="email"
                    autoComplete="email"
                    value={email}
                    onChange={(event) => setEmail(event.target.value)}
                    placeholder="nom@etablissement.fr"
                    maxLength={180}
                    required
                  />
                </div>
                <button className="button button-primary login-submit login-recovery-submit" type="submit" disabled={isSubmitting}>
                  {isSubmitting ? 'Envoi en cours…' : 'Envoyer le lien'}
                </button>
                <button className="login-recovery-link login-back-link" type="button" onClick={returnToLogin}>
                  Retour à « Se connecter »
                </button>
              </form>
            )
          ) : (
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
              <div className="login-actions">
                <button
                  className="login-recovery-link"
                  type="button"
                  onClick={() => {
                    setIsRecovering(true);
                    setError(null);
                  }}
                >
                  Mot de passe oublié ?
                </button>
                <button className="button button-primary login-submit" type="submit" disabled={isSubmitting}>
                  {isSubmitting ? 'Connexion…' : 'Se connecter'}
                </button>
              </div>
            </form>
          )}
        </section>
        <div className="login-photo" role="img" aria-label="Équipe médicale en salle d’opération">
          <img src="/img.png" alt="" />
          <span className="login-photo-caption">Un environnement de soins connecté</span>
        </div>
      </div>
    </main>
  );
}
