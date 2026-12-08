import { useCallback, useEffect, useState } from 'react';
import { useAuth } from '../controllers/AuthContext';
import { createUser, deleteUser, fetchUsers } from '../controllers/userController';
import { ROLES } from '../models/auth';
import { Icon } from './Icon';
import { ProblemAlert } from './ProblemAlert';
import { ConfirmAction } from '../shared/ui/ConfirmAction';

const roleLabels = {
  [ROLES.ADMIN]: 'Administrateur',
  [ROLES.ACCUEIL]: 'Accueil',
  [ROLES.MEDECIN]: 'Médecin',
  [ROLES.INFIRMIER]: 'Infirmier',
  [ROLES.FACTURATION]: 'Facturation',
};

const initialForm = {
  username: '',
  email: '',
  fullName: '',
  password: '',
  role: ROLES.MEDECIN,
};

export function SystemPage() {
  const [users, setUsers] = useState([]);
  const [form, setForm] = useState(initialForm);
  const [isLoading, setIsLoading] = useState(true);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [problem, setProblem] = useState(null);
  const [success, setSuccess] = useState('');
  const [deletingId, setDeletingId] = useState(null);
  const { user: currentUser } = useAuth();
  const activeUsers = users.filter((user) => user.active).length;
  const assignedRoles = new Set(users.flatMap((user) => user.roles || [])).size;

  const loadUsers = useCallback(async () => {
    setProblem(null);
    try {
      setUsers(await fetchUsers());
    } catch (error) {
      setProblem(error.problem || {
        title: 'Liste indisponible',
        detail: 'Impossible de charger les comptes. Réessayez.',
      });
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadUsers();
  }, [loadUsers]);

  const updateField = (event) => {
    const { name, value } = event.target;
    setForm((current) => ({ ...current, [name]: value }));
  };

  const submit = async (event) => {
    event.preventDefault();
    setProblem(null);
    setSuccess('');
    setIsSubmitting(true);
    try {
      const created = await createUser({
        username: form.username.trim(),
        email: form.email.trim(),
        fullName: form.fullName.trim(),
        password: form.password,
        role: form.role,
      });
      setForm(initialForm);
      setSuccess(`Le compte de ${created.fullName} a été créé.`);
      await loadUsers();
    } catch (error) {
      setProblem(error.problem || {
        title: 'Création impossible',
        detail: 'Le compte n’a pas pu être créé. Vérifiez les informations puis réessayez.',
      });
    } finally {
      setIsSubmitting(false);
    }
  };

  const removeUser = async (userToDelete) => {
    if (userToDelete.id === currentUser?.id || deletingId) {
      return;
    }

    setProblem(null);
    setSuccess('');
    setDeletingId(userToDelete.id);
    try {
      await deleteUser(userToDelete.id);
      setUsers((current) => current.filter((entry) => entry.id !== userToDelete.id));
      setSuccess(`Le compte de ${userToDelete.fullName} a été supprimé.`);
    } catch (error) {
      setProblem(error.problem || {
        title: 'Suppression impossible',
        detail: 'Le compte n’a pas pu être supprimé. Réessayez.',
      });
    } finally {
      setDeletingId(null);
    }
  };

  return (
    <section className="system-page">
      <header className="page-heading">
        <div>
          <p className="eyebrow">ADMINISTRATION</p>
          <h1>Gestion des comptes</h1>
          <p>Créez les accès des équipes et consultez les comptes MedGrid.</p>
        </div>
        <span className="heading-mark"><Icon name="shield" size={24} /></span>
      </header>

      <div className="kpi-grid system-kpi-grid" aria-label="Résumé des comptes">
        <article className="kpi-card">
          <span className="kpi-icon"><Icon name="users" size={19} /></span>
          <div><span className="kpi-label">Comptes enregistrés</span><strong className="kpi-value">{isLoading ? '—' : users.length}</strong></div>
          <span className="kpi-note">Comptes MedGrid</span>
        </article>
        <article className="kpi-card">
          <span className="kpi-icon kpi-icon-success"><Icon name="check" size={19} /></span>
          <div><span className="kpi-label">Comptes actifs</span><strong className="kpi-value">{isLoading ? '—' : activeUsers}</strong></div>
          <span className="kpi-note">Accès activés</span>
        </article>
        <article className="kpi-card">
          <span className="kpi-icon"><Icon name="shield" size={19} /></span>
          <div><span className="kpi-label">Rôles attribués</span><strong className="kpi-value">{isLoading ? '—' : assignedRoles}</strong></div>
          <span className="kpi-note">Profils métier utilisés</span>
        </article>
      </div>

      <ProblemAlert error={problem} />
      {success && <p className="success-message" role="status">{success}</p>}

      <div className="system-grid">
        <section className="surface-card create-user-card" aria-labelledby="create-user-heading">
          <div className="section-heading">
            <span className="section-icon"><Icon name="user" /></span>
            <div>
              <h2 id="create-user-heading">Créer un compte</h2>
              <p>Les identifiants sont enregistrés de manière sécurisée.</p>
            </div>
          </div>
          <form className="account-form" onSubmit={submit}>
            <label htmlFor="fullName">Nom complet</label>
            <input id="fullName" name="fullName" value={form.fullName} onChange={updateField} autoComplete="name" required maxLength={150} />

            <div className="form-row">
              <div>
                <label htmlFor="username">Identifiant</label>
                <input id="username" name="username" value={form.username} onChange={updateField} autoComplete="username" required maxLength={100} />
              </div>
              <div>
                <label htmlFor="email">Adresse e-mail</label>
                <input id="email" name="email" type="email" value={form.email} onChange={updateField} autoComplete="email" required maxLength={180} />
              </div>
            </div>

            <label htmlFor="role">Rôle</label>
            <select id="role" name="role" value={form.role} onChange={updateField}>
              {Object.values(ROLES).map((role) => (
                <option key={role} value={role}>{roleLabels[role]}</option>
              ))}
            </select>

            <label htmlFor="new-password">Mot de passe temporaire</label>
            <input
              id="new-password"
              name="password"
              type="password"
              value={form.password}
              onChange={updateField}
              autoComplete="new-password"
              minLength={8}
              required
            />
            <p className="field-hint">Au moins 8 caractères. Le compte sera activé dès sa création.</p>

            <button className="button button-primary submit-button" type="submit" disabled={isSubmitting}>
              <Icon name="plus" size={17} />
              {isSubmitting ? 'Création en cours…' : 'Créer le compte'}
            </button>
          </form>
        </section>

        <section className="surface-card users-card" aria-labelledby="users-heading">
          <div className="section-heading users-heading">
            <span className="section-icon"><Icon name="users" /></span>
            <div>
              <h2 id="users-heading">Comptes existants</h2>
              <p>{isLoading ? 'Chargement des comptes…' : `${users.length} compte${users.length === 1 ? '' : 's'} enregistré${users.length === 1 ? '' : 's'}`}</p>
            </div>
            <button className="icon-button refresh-button" type="button" onClick={() => void loadUsers()} aria-label="Actualiser la liste" disabled={isLoading}>
              <Icon name="activity" size={17} />
            </button>
          </div>

          {isLoading ? (
            <div className="list-state" role="status">Chargement des comptes…</div>
          ) : users.length === 0 ? (
            <div className="list-state">Aucun compte disponible.</div>
          ) : (
            <div className="user-list">
              {users.map((user) => (
                <article className="user-row" key={user.id}>
                  <span className="user-avatar user-avatar-small">
                    {user.fullName?.trim().charAt(0).toUpperCase() || <Icon name="user" size={16} />}
                  </span>
                  <div className="user-details">
                    <strong>{user.fullName}</strong>
                    <span>{user.username} <span aria-hidden="true">·</span> {user.email}</span>
                    <div className="role-badges">
                      {(user.roles || []).map((role) => (
                        <span className={`role-badge role-${role.toLowerCase()}`} key={role}>
                          {roleLabels[role] || role}
                        </span>
                      ))}
                    </div>
                  </div>
                  <div className="user-row-actions">
                    <span className={user.active ? 'account-status is-active' : 'account-status is-inactive'}>
                      <span aria-hidden="true" />
                      {user.active ? 'Actif' : 'Désactivé'}
                    </span>
                    <ConfirmAction
                      buttonClassName="icon-button delete-user-button"
                      triggerLabel={`Supprimer le compte de ${user.fullName}`}
                      triggerTitle={user.id === currentUser?.id ? 'Vous ne pouvez pas supprimer votre propre compte' : 'Supprimer ce compte'}
                      disabled={user.id === currentUser?.id || deletingId !== null}
                      busy={deletingId === user.id}
                      title="Supprimer ce compte ?"
                      detail={`Le compte de ${user.fullName} (${user.username}) sera supprimé définitivement.`}
                      confirmLabel="Supprimer le compte"
                      onConfirm={() => removeUser(user)}
                    >
                      <Icon name="trash" size={16} />
                    </ConfirmAction>
                  </div>
                </article>
              ))}
            </div>
          )}
        </section>
      </div>
    </section>
  );
}
