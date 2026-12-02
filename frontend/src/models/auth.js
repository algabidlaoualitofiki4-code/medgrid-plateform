export const ROLES = Object.freeze({
  ACCUEIL: 'ACCUEIL',
  MEDECIN: 'MEDECIN',
  INFIRMIER: 'INFIRMIER',
  FACTURATION: 'FACTURATION',
  ADMIN: 'ADMIN',
});

export function isRole(value) {
  return Object.values(ROLES).includes(value);
}

export function toAuthUser(profile) {
  return {
    id: profile.id,
    username: profile.username,
    fullName: profile.fullName,
    roles: profile.roles.filter(isRole),
  };
}
