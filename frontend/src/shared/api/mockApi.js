const UNITS = ['USI-A', 'USI-B', 'URG-1', 'MED-1'];
const VITALS = [
  ['HEART_RATE', 'bpm', 74],
  ['SPO2', '%', 97],
  ['BLOOD_PRESSURE_SYS', 'mmHg', 118],
  ['BLOOD_PRESSURE_DIA', 'mmHg', 76],
  ['TEMPERATURE', '°C', 36.8],
];
const STATUSES = ['LIBRE', 'OCCUPE', 'NETTOYAGE', 'HORS_SERVICE'];
const UUIDS = [
  '00000000-0000-4000-8000-000000000001',
  '00000000-0000-4000-8000-000000000002',
  '00000000-0000-4000-8000-000000000003',
];

const now = () => new Date().toISOString();
const beds = Array.from({ length: 52 }, (_, index) => {
  const unitId = UNITS[Math.floor(index / 13)];
  const bedId = `${unitId}-${String((index % 13) + 1).padStart(2, '0')}`;
  const status = STATUSES[index % STATUSES.length];
  return {
    bedId,
    unitId,
    status,
    admissionId: status === 'OCCUPE' ? `DEMO-ADM-${index + 1}` : '',
    patientId: status === 'OCCUPE' ? `DEMO-PAT-${index + 1}` : '',
    version: 0,
    severity: ['NORMAL', 'SURVEILLANCE', 'CRITIQUE'][index % 3],
    updatedAt: now(),
  };
});
const devices = beds.map((bed, index) => ({
  deviceId: `SIM-${bed.bedId}`,
  bedId: bed.bedId,
  unitId: bed.unitId,
  patientId: bed.patientId,
  profile: ['NORMAL', 'SURVEILLANCE', 'CRITIQUE'][index % 3],
  connected: true,
  generatedCount: 0,
  sentCount: 0,
}));

const patients = [
  {
    id: UUIDS[0],
    firstName: 'Patient',
    lastName: 'Démo 01',
    dateOfBirth: '1984-05-12',
    gender: 'OTHER',
    medicalRecordNumber: 'DEMO-MRN-001',
  },
  {
    id: UUIDS[1],
    firstName: 'Patient',
    lastName: 'Démo 02',
    dateOfBirth: '1971-11-03',
    gender: 'OTHER',
    medicalRecordNumber: 'DEMO-MRN-002',
  },
  {
    id: UUIDS[2],
    firstName: 'Patient',
    lastName: 'Démo 03',
    dateOfBirth: '1992-02-20',
    gender: 'OTHER',
    medicalRecordNumber: 'DEMO-MRN-003',
  },
];

const admissions = [];
const appointments = [];
const invoices = [];
const invoiceIdempotencyKeys = new Map();
const demoUsers = [];
const alerts = [
  {
    id: 1001,
    bedId: 'USI-A-03',
    patientId: 'DEMO-PAT-03',
    type: 'SPO2',
    valeur: 88,
    regle: 'Seuil de simulation critique',
    gravite: 'CRITIQUE',
    statut: 'OUVERTE',
    createdAt: now(),
  },
  {
    id: 1002,
    bedId: 'URG-1-02',
    patientId: 'DEMO-PAT-14',
    type: 'HEART_RATE',
    valeur: 112,
    regle: 'Seuil de simulation de surveillance',
    gravite: 'ALERTE',
    statut: 'OUVERTE',
    createdAt: now(),
  },
  {
    id: 1003,
    bedId: 'MED-1-07',
    patientId: 'DEMO-PAT-46',
    type: 'TEMPERATURE',
    valeur: 37.8,
    regle: 'Seuil de simulation de surveillance',
    gravite: 'INFO',
    statut: 'ACQUITTEE',
    createdAt: now(),
  },
];

const doctors = [
  {
    id: UUIDS[0],
    nom: 'Exemple',
    prenom: 'Médecin',
    specialite: 'Médecine interne',
    actif: true,
  },
  {
    id: UUIDS[1],
    nom: 'Exemple',
    prenom: 'Soignant',
    specialite: 'Urgences',
    actif: true,
  },
];
const slots = [];

let simulation = {
  state: 'STOPPED',
  ratePerSecond: 200,
  durationSeconds: 60,
  selectedDeviceCount: 52,
  connectedDeviceCount: 52,
  generatedCount: 0,
  sentCount: 0,
  persistedCount: 0,
  rejectedCount: 0,
  failedBatches: 0,
  lastError: '',
};
let selectedSimulationDeviceIds = devices.map((device) => device.deviceId);

function updateSimulationProgress() {
  if (simulation.state !== 'RUNNING' || !simulation.startedAt) return;
  const elapsedMs = Math.min(
    Date.now() - new Date(simulation.startedAt).getTime(),
    simulation.durationSeconds * 1000,
  );
  const currentCount = Math.floor((elapsedMs * simulation.ratePerSecond) / 1000);
  const delta = Math.max(0, currentCount - simulation.generatedCount);
  simulation.generatedCount = currentCount;
  simulation.sentCount = currentCount;
  simulation.persistedCount = currentCount;
  simulation.rejectedCount += 0;
  devices.filter((device) => selectedSimulationDeviceIds.includes(device.deviceId)).forEach((device) => {
    device.generatedCount += Math.floor(delta / Math.max(simulation.selectedDeviceCount, 1));
    device.sentCount += Math.floor(delta / Math.max(simulation.selectedDeviceCount, 1));
  });
  if (elapsedMs >= simulation.durationSeconds * 1000) simulation.state = 'STOPPED';
}

function mockPdfResponse() {
  const streamContent = 'BT /F1 16 Tf 48 64 Td (MedGrid demo invoice) Tj ET';
  const objects = [
    '<< /Type /Catalog /Pages 2 0 R >>',
    '<< /Type /Pages /Kids [3 0 R] /Count 1 >>',
    '<< /Type /Page /Parent 2 0 R /MediaBox [0 0 300 120] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>',
    '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>',
    `<< /Length ${new TextEncoder().encode(streamContent).length} >>\nstream\n${streamContent}\nendstream`,
  ];
  let document = '%PDF-1.4\n';
  const offsets = [0];
  objects.forEach((object, index) => {
    offsets.push(document.length);
    document += `${index + 1} 0 obj\n${object}\nendobj\n`;
  });
  const xrefOffset = document.length;
  document += `xref\n0 ${objects.length + 1}\n0000000000 65535 f \n`;
  offsets.slice(1).forEach((offset) => {
    document += `${String(offset).padStart(10, '0')} 00000 n \n`;
  });
  document += `trailer\n<< /Size ${objects.length + 1} /Root 1 0 R >>\nstartxref\n${xrefOffset}\n%%EOF`;
  return new Response(document, { headers: { 'Content-Type': 'application/pdf' } });
}

function seriesFor(bedId, limit = 48) {
  return Array.from({ length: Math.min(limit, 48) }, (_, index) => {
    const [type, unit, base] = VITALS[index % VITALS.length];
    return {
      bedId,
      patientId: '',
      type,
      value: Number((base + Math.sin(index / 3) * (type === 'TEMPERATURE' ? 0.3 : 3)).toFixed(1)),
      unit,
      measuredAt: new Date(Date.now() - (limit - index) * 5000).toISOString(),
      severity: 'NORMAL',
    };
  });
}

function page(content, pageNumber = 0, size = 20) {
  return {
    content,
    page: {
      size,
      totalElements: content.length,
      totalPages: content.length ? Math.ceil(content.length / size) : 0,
      number: pageNumber,
    },
  };
}

export async function mockApiRequest(input, options = {}) {
  await Promise.resolve();
  const url = new URL(input, window.location.origin);
  const path = url.pathname;
  const method = (options.method || 'GET').toUpperCase();
  const data = options.body;

  if (path.endsWith('/auth/login')) {
    return {
      accessToken: crypto.randomUUID(),
      refreshToken: crypto.randomUUID(),
      expiresIn: 3600,
    };
  }
  if (path.endsWith('/auth/refresh')) {
    return {
      accessToken: crypto.randomUUID(),
      refreshToken: crypto.randomUUID(),
      expiresIn: 3600,
    };
  }
  if (path.endsWith('/auth/me')) {
    return {
      id: UUIDS[0],
      username: 'demo',
      fullName: 'Utilisateur Démo',
      roles: ['ADMIN', 'MEDECIN', 'INFIRMIER', 'ACCUEIL', 'FACTURATION'],
    };
  }
  if (path.endsWith('/auth/logout')) return undefined;
  if (path === '/api/v1/auth/users' && method === 'GET') return [...demoUsers];
  if (path === '/api/v1/auth/users' && method === 'POST') {
    const user = {
      id: crypto.randomUUID(),
      username: data?.username,
      email: data?.email,
      fullName: data?.fullName,
      roles: data?.role ? [data.role] : [],
      active: true,
    };
    demoUsers.push(user);
    return user;
  }
  const userMatch = path.match(/^\/api\/v1\/auth\/users\/([^/]+)$/);
  if (userMatch && method === 'DELETE') {
    const userId = decodeURIComponent(userMatch[1]);
    const index = demoUsers.findIndex((user) => user.id === userId);
    if (index < 0) throw new Error('Compte de démonstration introuvable.');
    demoUsers.splice(index, 1);
    return undefined;
  }

  if (path === '/api/v1/lits/disponibilite') {
    const unitId = url.searchParams.get('unitId');
    const selected = beds.filter((bed) => !unitId || bed.unitId === unitId);
    const counts = Object.fromEntries(STATUSES.map((status) => [status, selected.filter((bed) => bed.status === status).length]));
    return { unitId, total: selected.length, available: counts.LIBRE, counts };
  }
  if (path === '/api/v1/lits' && method === 'GET') {
    const unitId = url.searchParams.get('unitId');
    const status = url.searchParams.get('status');
    return beds.filter((bed) => (!unitId || bed.unitId === unitId) && (!status || bed.status === status));
  }
  if (path.startsWith('/api/v1/lits/') && path.endsWith('/statut') && method === 'PATCH') {
    const bedId = decodeURIComponent(path.split('/').at(-2));
    const bed = beds.find((item) => item.bedId === bedId);
    if (!bed) throw new Error('Lit de démonstration introuvable.');
    Object.assign(bed, data, { updatedAt: now(), version: bed.version + 1 });
    return bed;
  }
  if (path.startsWith('/api/v1/constantes/')) {
    const bedId = url.searchParams.get('bedId') || 'USI-A-01';
    const measurements = seriesFor(bedId);
    if (path.endsWith('/dernieres')) {
      return VITALS.map(([type]) => [...measurements].reverse().find((measurement) => measurement.type === type));
    }
    return {
      bedId,
      from: null,
      to: null,
      measurements,
    };
  }

  if (path === '/api/v1/simulateur/statut') {
    updateSimulationProgress();
    return { ...simulation };
  }
  if (path === '/api/v1/simulateur/demarrer' && method === 'POST') {
    const selectedDevices = devices.filter((device) =>
      (!data?.unitIds?.length || data.unitIds.includes(device.unitId))
      && (!data?.bedIds?.length || data.bedIds.includes(device.bedId)));
    simulation = {
      ...simulation,
      state: 'RUNNING',
      ratePerSecond: data?.ratePerSecond || 200,
      durationSeconds: data?.durationSeconds || 60,
      selectedDeviceCount: selectedDevices.length || 52,
      connectedDeviceCount: selectedDevices.filter((device) => device.connected).length,
      startedAt: now(),
      lastError: '',
    };
    selectedSimulationDeviceIds = selectedDevices.map((device) => device.deviceId);
    devices.forEach((device) => {
      if (!data?.unitIds?.length || data.unitIds.includes(device.unitId)) device.profile = data?.profile || device.profile;
    });
    return { ...simulation };
  }
  if (path === '/api/v1/simulateur/arreter' && method === 'POST') {
    updateSimulationProgress();
    simulation = { ...simulation, state: 'STOPPED' };
    return { ...simulation };
  }
  if (path === '/api/v1/simulateur/debit' && method === 'PUT') {
    updateSimulationProgress();
    simulation = { ...simulation, ...data };
    return { ...simulation };
  }
  if (path === '/api/v1/simulateur/appareils') {
    const unitId = url.searchParams.get('unitId');
    return devices.filter((device) => !unitId || device.unitId === unitId);
  }
  const deviceAction = path.match(/^\/api\/v1\/simulateur\/appareils\/([^/]+)\/(deconnecter|reconnecter)$/);
  if (deviceAction && method === 'POST') {
    const device = devices.find((item) => item.deviceId === decodeURIComponent(deviceAction[1]));
    if (!device) throw new Error('Appareil de démonstration introuvable.');
    device.connected = deviceAction[2] === 'reconnecter';
    simulation.connectedDeviceCount = devices
      .filter((item) => selectedSimulationDeviceIds.includes(item.deviceId) && item.connected)
      .length;
    return { ...device };
  }
  if (path === '/api/v1/simulateur/rafale' && method === 'POST') {
    const count = data?.count || 0;
    simulation.generatedCount += count;
    simulation.sentCount += count;
    simulation.persistedCount += count;
    return {
      generatedCount: count,
      sentCount: count,
      receivedCount: count,
      persistedCount: count,
      rejectedCount: 0,
      succeeded: true,
      detail: '',
    };
  }

  if (path === '/api/v1/alertes') {
    const status = url.searchParams.get('statut');
    return alerts.filter((alert) => !status || alert.statut === status);
  }
  const acknowledgeMatch = path.match(/^\/api\/v1\/alertes\/(\d+)\/acquittement$/);
  if (acknowledgeMatch && method === 'POST') {
    const alert = alerts.find((item) => item.id === Number(acknowledgeMatch[1]));
    if (!alert) throw new Error('Alerte de démonstration introuvable.');
    Object.assign(alert, { statut: 'ACQUITTEE', acquitteeAt: now(), acquitteePar: 'demo' });
    return alert;
  }

  if (path === '/api/v1/patients/search') {
    const query = (url.searchParams.get('lastName') || '').toLowerCase();
    const dateOfBirth = url.searchParams.get('dateOfBirth');
    return patients.filter((patient) =>
      patient.lastName.toLowerCase().includes(query)
      && (!dateOfBirth || patient.dateOfBirth === dateOfBirth));
  }
  if (path === '/api/v1/patients' && method === 'POST') {
    const patient = { ...data, id: crypto.randomUUID(), createdAt: now(), updatedAt: now() };
    patients.push(patient);
    return patient;
  }
  const patientMatch = path.match(/^\/api\/v1\/patients\/([^/]+)$/);
  if (patientMatch) {
    const patient = patients.find((item) => item.id === patientMatch[1]);
    if (!patient) throw new Error('Patient de démonstration introuvable.');
    return patient;
  }
  if (path === '/api/v1/admissions' && method === 'GET') {
    const patientId = url.searchParams.get('patientId');
    return admissions.filter((admission) => !patientId || admission.patientId === patientId);
  }
  if (path === '/api/v1/admissions' && method === 'POST') {
    const patient = patients.find((item) => item.id === data?.patientId);
    const admission = {
      ...data,
      id: crypto.randomUUID(),
      patientFirstName: patient?.firstName || '',
      patientLastName: patient?.lastName || '',
      status: 'EN_COURS',
      degraded: false,
      createdAt: now(),
      updatedAt: now(),
    };
    admissions.push(admission);
    return admission;
  }
  const admissionAction = path.match(/^\/api\/v1\/admissions\/([^/]+)(?:\/(reserve-bed|confirm))?$/);
  if (admissionAction) {
    const admission = admissions.find((item) => item.id === admissionAction[1]) || admissions[0];
    if (admission && method === 'POST' && admissionAction[2] === 'reserve-bed') {
      Object.assign(admission, { status: 'LIT_RESERVE', bedNumber: data?.preferredBedNumber || '01' });
    }
    if (admission && method === 'POST' && admissionAction[2] === 'confirm') {
      Object.assign(admission, {
        status: 'EN_ATTENTE_MUTUELLE',
        mutualStatus: 'PENDING',
        mutualNumber: data?.mutualNumber,
      });
    }
    if (!admission) throw new Error('Admission de démonstration introuvable.');
    return admission;
  }

  if (path === '/api/v1/medecins' && method === 'GET') {
    return page(doctors);
  }
  if (path === '/api/v1/medecins' && method === 'POST') {
    const doctor = { ...data, id: crypto.randomUUID(), actif: true };
    doctors.push(doctor);
    return doctor;
  }
  const doctorSlots = path.match(/^\/api\/v1\/medecins\/([^/]+)\/creneaux$/);
  if (doctorSlots && method === 'GET') return slots.filter((slot) => slot.medecinId === doctorSlots[1]);
  if (doctorSlots && method === 'POST') {
    const slot = { ...data, id: crypto.randomUUID(), medecinId: doctorSlots[1] };
    slots.push(slot);
    return slot;
  }
  const slotDelete = path.match(/^\/api\/v1\/creneaux\/([^/]+)$/);
  if (slotDelete && method === 'DELETE') {
    const index = slots.findIndex((slot) => slot.id === slotDelete[1]);
    if (index < 0) throw new Error('Créneau de démonstration introuvable.');
    slots.splice(index, 1);
    return undefined;
  }
  if (path === '/api/v1/rendez-vous' && method === 'POST') {
    const slot = slots.find((item) => item.id === data?.creneauId);
    const appointment = {
      ...data,
      id: crypto.randomUUID(),
      medecinId: slot?.medecinId || '',
      statut: 'PLANIFIE',
      createdAt: now(),
    };
    appointments.push(appointment);
    return appointment;
  }
  const appointmentMatch = path.match(/^\/api\/v1\/rendez-vous\/([^/]+)(?:\/(annulation|deplacement))?$/);
  if (appointmentMatch) {
    const appointment = appointments.find((item) => item.id === appointmentMatch[1]);
    if (!appointment) throw new Error('Rendez-vous de démonstration introuvable.');
    if (appointment && appointmentMatch[2] === 'annulation') appointment.statut = 'ANNULE';
    if (appointment && appointmentMatch[2] === 'deplacement') {
      const slot = slots.find((item) => item.id === data?.nouveauCreneauId);
      appointment.creneauId = data?.nouveauCreneauId;
      appointment.medecinId = slot?.medecinId || appointment.medecinId;
    }
    return appointment;
  }

  if (path === '/api/v1/mutuelle/couverture') {
    return {
      eligible: true,
      mutuelleCode: 'DEMO',
      coverageRate: 0.8,
      remainingCeiling: 1200,
    };
  }
  if (path === '/api/v1/factures/synthese') {
    const total = (status) => invoices
      .filter((invoice) => !status || invoice.statut === status)
      .reduce((sum, invoice) => sum + Number(invoice.total || 0), 0);
    return {
      parStatut: [],
      totalFacture: total(),
      totalMutuelle: invoices.reduce((sum, invoice) => sum + Number(invoice.partMutuelle || 0), 0),
      totalPaye: invoices.reduce((sum, invoice) => sum + Number(invoice.paye || 0), 0),
      totalEnAttente: invoices.reduce((sum, invoice) => sum + Number(invoice.soldeRestant || 0), 0),
    };
  }
  if (path === '/api/v1/factures/tarifs') return [];
  if (path === '/api/v1/factures' && method === 'GET') {
    const status = url.searchParams.get('statut');
    const filtered = invoices.filter((invoice) => !status || invoice.statut === status);
    const pageIndex = Number(url.searchParams.get('page') || 0);
    const pageSize = Number(url.searchParams.get('size') || 20);
    const start = pageIndex * pageSize;
    return {
      contenu: filtered.slice(start, start + pageSize),
      page: pageIndex,
      taille: pageSize,
      totalElements: filtered.length,
      totalPages: Math.ceil(filtered.length / pageSize),
    };
  }
  if (path === '/api/v1/factures' && method === 'POST') {
    const idempotencyKey = options.headers?.get?.('Idempotency-Key') || options.headers?.['Idempotency-Key'];
    const existingId = idempotencyKey && invoiceIdempotencyKeys.get(idempotencyKey);
    if (existingId) return invoices.find((invoice) => invoice.id === existingId);
    const total = (data?.lignes || []).reduce(
      (sum, line) => sum + Number(line.quantite || 0) * Number(line.prixUnitaire || 0),
      0,
    );
    const invoice = {
      ...data,
      id: crypto.randomUUID(),
      statut: 'BROUILLON',
      total,
      partMutuelle: 0,
      resteACharge: 0,
      paye: 0,
      soldeRestant: 0,
      creeLe: now(),
    };
    invoices.push(invoice);
    if (idempotencyKey) invoiceIdempotencyKeys.set(idempotencyKey, invoice.id);
    return invoice;
  }
  const invoiceMatch = path.match(/^\/api\/v1\/factures\/([^/]+)(?:\/(emission|regularisation|paiements|pdf))?$/);
  if (invoiceMatch) {
    const invoice = invoices.find((item) => item.id === invoiceMatch[1]);
    if (!invoice) throw new Error('Facture de démonstration introuvable.');
    if (invoiceMatch[2] === 'pdf') return mockPdfResponse();
    if (invoiceMatch[2] === 'emission' || invoiceMatch[2] === 'regularisation') {
      invoice.statut = 'EMISE';
      invoice.soldeRestant = Number(invoice.total || 0) - Number(invoice.paye || 0);
    }
    if (invoiceMatch[2] === 'paiements') {
      invoice.paye += Number(data?.montant || 0);
      invoice.soldeRestant = Math.max(0, Number(invoice.total || 0) - invoice.paye);
      invoice.statut = invoice.soldeRestant === 0 ? 'PAYEE' : 'PAYEE_PARTIELLEMENT';
    }
    return invoice;
  }
  if (path === '/api/v1/audit') {
    const content = Array.from({ length: 8 }, (_, index) => ({
      id: `demo-audit-${index + 1}`,
      eventId: `demo-event-${index + 1}`,
      patientId: `DEMO-PAT-${index + 1}`,
      horodatage: new Date(Date.now() - index * 60_000).toISOString(),
      evenement: 'audit.acces',
      utilisateur: 'Utilisateur Démo',
      ressource: `dossier-${index + 1}`,
      action: 'CONSULTATION',
    }));
    return page(content, Number(url.searchParams.get('page') || 0));
  }

  throw new Error(`Aucune réponse mock définie pour ${method} ${path}`);
}
