import { useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { confirmPasswordReset } from '../controllers/passwordController';
import { Icon } from './Icon';
import { LoginGeometry } from './LoginGeometry';
import MedGridSerpentLogo from './MedGridSerpentLogo';
import { ProblemAlert } from './ProblemAlert';

export function PasswordResetPage() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token') || '';
  const [password, setPassword] = useState('');
  const [confirmation, setConfirmation] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirmation, setShowConfirmation] = useState(false);
  const [error, setError] = useState(null);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [isComplete, setIsComplete] = useState(false);

  const submit = async (event) => {
    event.preventDefault();
    setError(null);
    if (!token) {
      setError({ title: 'Lien invalide', detail: 'Ce lien de réinitialisation est invalide ou expiré.' });
      return;
    }
    if (password !== confirmation) {
      setError({ title: 'Confirmation incorrecte', detail: 'Les deux mots de passe ne correspondent pas.' });
      return;
    }

    setIsSubmitting(true);
    try {
      await confirmPasswordReset(token, password);
      setIsComplete(true);
    } catch (reason) {
      setError(reason?.problem || {
        title: 'Réinitialisation impossible',
        detail: 'Le lien ne peut pas être utilisé. Demandez un nouveau lien de réinitialisation.',
      });
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <main className="login-page">
      <LoginGeometry />
      <div className="login-layout password-reset-layout">
        <section className="login-panel">
          <div className="brand login-brand">
            <MedGridSerpentLogo className="brand-logo" />
            <span>MedGrid</span>
          </div>
          <h1>{isComplete ? 'Mot de passe modifié' : 'Choisir un nouveau mot de passe'}</h1>
          <ProblemAlert error={error} />
          {isComplete ? (
            <div className="login-recovery-result" role="status">
              <p>Votre mot de passe a été réinitialisé. Vous pouvez maintenant vous connecter.</p>
              <Link className="button button-primary login-submit" to="/login">
                Retour à la connexion
              </Link>
            </div>
          ) : (
            <form onSubmit={submit} className="login-form">
              <label htmlFor="reset-password">Nouveau mot de passe</label>
              <div className="input-with-icon password-input">
                <Icon name="key" className="input-icon" />
                <input
                  id="reset-password"
                  type={showPassword ? 'text' : 'password'}
                  autoComplete="new-password"
                  value={password}
                  onChange={(event) => setPassword(event.target.value)}
                  minLength={8}
                  maxLength={72}
                  required
                />
                <button
                  className="password-toggle"
                  type="button"
                  aria-label={showPassword ? 'Masquer le nouveau mot de passe' : 'Afficher le nouveau mot de passe'}
                  aria-pressed={showPassword}
                  onClick={() => setShowPassword((visible) => !visible)}
                >
                  <Icon name={showPassword ? 'eyeOff' : 'eye'} size={18} />
                </button>
              </div>
              <label htmlFor="reset-confirmation">Confirmer le mot de passe</label>
              <div className="input-with-icon password-input">
                <Icon name="key" className="input-icon" />
                <input
                  id="reset-confirmation"
                  type={showConfirmation ? 'text' : 'password'}
                  autoComplete="new-password"
                  value={confirmation}
                  onChange={(event) => setConfirmation(event.target.value)}
                  minLength={8}
                  maxLength={72}
                  required
                />
                <button
                  className="password-toggle"
                  type="button"
                  aria-label={showConfirmation ? 'Masquer la confirmation' : 'Afficher la confirmation'}
                  aria-pressed={showConfirmation}
                  onClick={() => setShowConfirmation((visible) => !visible)}
                >
                  <Icon name={showConfirmation ? 'eyeOff' : 'eye'} size={18} />
                </button>
              </div>
              <button className="button button-primary login-submit login-recovery-submit" type="submit" disabled={isSubmitting}>
                {isSubmitting ? 'Enregistrement…' : 'Enregistrer le mot de passe'}
              </button>
              <Link className="login-recovery-link login-back-link" to="/login">
                Retour à « Se connecter »
              </Link>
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
