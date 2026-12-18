let pollTimer = null;
const trackingMaps = {};
const nextUrl = new URLSearchParams(window.location.search).get('next');

document.addEventListener('DOMContentLoaded', () => {
  if (getClientToken() && getCurrentClient()) {
    showDashboardView();
  }
});

function setAuthMode(mode) {
  const isLogin = mode === 'login';
  document.getElementById('loginForm').classList.toggle('hidden', !isLogin);
  document.getElementById('registerForm').classList.toggle('hidden', isLogin);
  document.getElementById('authTabLogin').classList.toggle('active', isLogin);
  document.getElementById('authTabRegister').classList.toggle('active', !isLogin);
}

function quickLogin(ident) {
  document.getElementById('loginIdent').value = ident;
  document.getElementById('loginPass').value = 'client2026';
  document.getElementById('loginForm').requestSubmit();
}

async function handleClientLogin(e) {
  e.preventDefault();
  try {
    const res = await fetch(`${API}/auth/client/login`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        identifiant: document.getElementById('loginIdent').value,
        motDePasse: document.getElementById('loginPass').value
      })
    });
    const data = await res.json();
    if (!res.ok) throw new Error(data.error || 'Connexion échouée');
    saveClientSession(data.token, data.client);
    showToast('Bienvenue ' + data.client.nomComplet + ' !');
    if (nextUrl) { window.location.href = nextUrl; return; }
    showDashboardView();
  } catch (err) {
    showToast(err.message, 'error');
  }
}

async function handleClientRegister(e) {
  e.preventDefault();
  try {
    const res = await fetch(`${API}/auth/client/register`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        typeClient: document.getElementById('regType').value,
        nom: document.getElementById('regNom').value,
        prenom: document.getElementById('regPrenom').value,
        telephone: document.getElementById('regTel').value,
        email: document.getElementById('regEmail').value,
        adresse: document.getElementById('regAdresse').value,
        motDePasse: document.getElementById('regPass').value
      })
    });
    const data = await res.json();
    if (!res.ok) throw new Error(data.error || 'Inscription échouée');
    saveClientSession(data.token, data.client);
    showToast('Compte créé !');
    if (nextUrl) { window.location.href = nextUrl; return; }
    showDashboardView();
  } catch (err) {
    showToast(err.message, 'error');
  }
}

function showDashboardView() {
  const c = getCurrentClient();
  document.getElementById('authView').classList.add('hidden');
  document.getElementById('dashboardView').classList.remove('hidden');
  if (c) {
    document.getElementById('heroSub').textContent = `${c.nomComplet} · ${c.telephone} · ${c.email}`;
  }
  loadClientDossiers();
  if (pollTimer) clearInterval(pollTimer);
  pollTimer = setInterval(refreshGpsOnly, 4000);
}

function switchTab(tab) {
  document.getElementById('tabDossiers').classList.toggle('hidden', tab !== 'dossiers');
  document.getElementById('tabReclamations').classList.toggle('hidden', tab !== 'reclamations');
  document.getElementById('tabBtnDossiers').classList.toggle('active', tab === 'dossiers');
  document.getElementById('tabBtnRecs').classList.toggle('active', tab === 'reclamations');
}

async function loadClientDossiers() {
  try {
    const data = await clientApiFetch('/client/dossiers');
    renderDossiers(data.dossiers || []);
    renderReclamations(data.reclamations || [], data.dossiers || []);
  } catch (err) {
    showToast(err.message, 'error');
  }
}

async function refreshGpsOnly() {
  if (!getClientToken()) return;
  try {
    const data = await clientApiFetch('/client/dossiers');
    for (const d of (data.dossiers || [])) {
      if (d.prestation && d.prestation.positionGps && trackingMaps[d.prestation.id]) {
        const pos = d.prestation.positionGps;
        trackingMaps[d.prestation.id].truckMarker.setLatLng([pos.latitude, pos.longitude]);
        const el = document.getElementById(`gpsStatus-${d.prestation.id}`);
        if (el) el.innerHTML = `${iconSvg('truck')}<strong>${formatPhaseLabel(pos.phaseTrajet)}</strong> · ${Math.round(pos.vitesseKmh)} km/h · Mis à jour : ${pos.horodatage}`;
      }
    }
  } catch (e) {}
}

function renderDossiers(dossiers) {
  const container = document.getElementById('dossiersContainer');
  Object.keys(trackingMaps).forEach(k => {
    try { trackingMaps[k].map.remove(); } catch (e) {}
    delete trackingMaps[k];
  });

  if (!dossiers.length) {
    container.innerHTML = `
      <div class="card" style="text-align:center;padding:36px;">
        <h3>Aucune commande pour le moment</h3>
        <p style="margin-bottom:14px;">Passez votre première demande avec localisation GPS sur la carte d'Abidjan.</p>
        <a class="btn btn-primary" href="commander.html">Commander un déménagement</a>
      </div>`;
    return;
  }

  container.innerHTML = dossiers.map(renderDossierCard).join('');
  dossiers.forEach(d => {
    if (d.prestation && (d.prestation.etat === 'EN_PREPARATION' || d.prestation.etat === 'EN_COURS')) {
      initTrackingMap(d);
    }
  });
}

function renderDossierCard(d) {
  const distTxt = d.geo && d.geo.distanceKm ? ` · <strong>${d.geo.distanceKm} km</strong>` : '';
  let devisHtml = '';
  if (d.devis) {
    const dv = d.devis;
    const lignesHtml = (dv.lignes || []).map(l => `
      <tr><td>${l.designation}</td><td>${l.quantite}</td><td>${formatFcfa(l.prixUnitaire)}</td><td><strong>${formatFcfa(l.sousTotal)}</strong></td></tr>`).join('');
    devisHtml = `
      <div style="margin-top:14px;padding:14px;background:#F8FAFC;border-radius:12px;border:1px solid var(--border);">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;">
          <div><strong>Devis ${dv.reference}</strong> · Valide jusqu'au ${dv.dateValidite}</div>
          <span class="badge ${badgeClass(dv.statut)}">${dv.statut}</span>
        </div>
        ${lignesHtml ? `<table class="data-table"><thead><tr><th>Prestation</th><th>Qté</th><th>P.U.</th><th>Sous-total</th></tr></thead><tbody>${lignesHtml}</tbody></table>` : ''}
        <div style="display:flex;justify-content:space-between;align-items:center;margin-top:10px;flex-wrap:wrap;gap:8px;">
          <div style="font-size:1.1rem;font-weight:800;color:var(--primary-dark);">Total TTC : ${formatFcfa(dv.montantTotal)}</div>
          ${dv.statut === 'EMIS' ? `<div style="display:flex;gap:8px;"><button class="btn btn-primary btn-sm" onclick="decideDevis(${dv.id}, true)">Accepter</button><button class="btn btn-danger btn-sm" onclick="decideDevis(${dv.id}, false)">Refuser</button></div>` : ''}
        </div>
      </div>`;
  } else {
    devisHtml = `<div style="margin-top:10px;padding:10px 14px;background:#EFF6FF;border-radius:10px;color:#1D4ED8;font-size:0.86rem;">${iconSvg('clock')}Demande transmise à l'Agent de gestion (Back-Office JavaFX). Votre devis en FCFA apparaîtra ici.</div>`;
  }

  let payHtml = '';
  if (d.reservation) {
    const r = d.reservation;
    const payList = (d.paiements || []).map(p => `
      <div style="display:flex;justify-content:space-between;font-size:0.84rem;padding:4px 0;border-bottom:1px solid #E2E8F0;">
        <span>${p.reference} (${p.modePaiement}${p.operateur ? ' · ' + p.operateur : ''})</span>
        <span><strong>${formatFcfa(p.montantPaye)}</strong> <span class="badge ${badgeClass(p.statut)}">${p.statut}</span></span>
      </div>`).join('');
    payHtml = `
      <div style="margin-top:12px;padding:14px;background:#FFFBEB;border-radius:12px;border:1px solid #FDE68A;">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:6px;">
          <div>${iconSvg('calendar')}<strong>Réservation ${r.reference}</strong> : ${r.dateHeureDebut} → ${r.dateHeureFin}</div>
          <span class="badge ${badgeClass(r.statut)}">${r.statut}</span>
        </div>
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;">
          <div style="font-size:0.88rem;">Payé : <strong>${formatFcfa(d.totalPaye)}</strong> · Reste : <strong>${formatFcfa(d.resteAPayer)}</strong></div>
          ${d.resteAPayer > 0 ? `<button class="btn btn-accent btn-sm" onclick="openPayModal(${r.id}, '${r.reference}', ${d.devis ? d.devis.montantTotal : 0}, ${d.resteAPayer})">${iconSvg('card')}Payer (Mobile Money / Espèces)</button>` : '<span class="badge badge-ok">Soldé</span>'}
        </div>
        ${payList ? `<div style="margin-top:8px;">${payList}</div>` : ''}
      </div>`;
  }

  let prestHtml = '';
  if (d.prestation) {
    const p = d.prestation;
    const steps = ['PLANIFIEE', 'EN_PREPARATION', 'EN_COURS', 'TERMINEE'];
    const labels = ['Planifiée', 'En préparation', 'En cours', 'Terminée'];
    const idx = steps.indexOf(p.etat);
    const tlHtml = steps.map((s, i) => `<div class="tl-step ${i < idx ? 'done' : (i === idx ? 'active' : '')}">${i + 1}. ${labels[i]}</div>`).join('');
    const gpsActive = p.etat === 'EN_PREPARATION' || p.etat === 'EN_COURS';
    const shareUrl = `suivi.html?token=${encodeURIComponent(p.shareToken)}`;
    prestHtml = `
      <div style="margin-top:14px;padding:14px;background:#fff;border-radius:12px;border:1.5px solid #CBE4DC;">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;">
          <div><strong>${iconSvg('truck')}Suivi en direct</strong> · ${p.vehicule} · Chauffeur : <strong>${p.chauffeurNom}</strong></div>
          <span class="badge ${badgeClass(p.etat)}">${p.etat}</span>
        </div>
        <div class="timeline">${tlHtml}</div>
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:8px;">
          <div class="pin-box">${iconSvg('key')}Code PIN fin de mission : <span style="font-size:1.1rem;letter-spacing:2px;">${p.codeConfirmation}</span></div>
          <a class="btn btn-outline btn-sm" href="${shareUrl}" target="_blank">${iconSvg('share')}Partager le suivi (WhatsApp)</a>
        </div>
        ${gpsActive ? `
          <div id="gpsStatus-${p.id}" style="font-size:0.86rem;color:var(--primary-dark);margin-bottom:8px;">
            ${p.positionGps ? `${iconSvg('truck')}<strong>${formatPhaseLabel(p.positionGps.phaseTrajet)}</strong> · ${Math.round(p.positionGps.vitesseKmh)} km/h · Mis à jour : ${p.positionGps.horodatage}` : `${iconSvg('radio')}En attente du signal GPS...`}
          </div>
          <div id="trackMap-${p.id}" class="map-box"></div>` : ''}
      </div>`;
  }

  return `
    <div class="card" style="margin-bottom:18px;">
      <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:8px;">
        <div>
          <span style="font-size:0.8rem;font-weight:800;color:var(--primary);">${d.reference}</span>
          <h3 style="margin:2px 0 4px;">${d.adresseDepart} → ${d.adresseArrivee}</h3>
          <div style="font-size:0.85rem;color:var(--muted);">Date : <strong>${d.dateSouhaitee}</strong> · ${d.typeLogement} (${d.volumeEstimatif} m³)${distTxt}</div>
        </div>
        <span class="badge ${badgeClass(d.statut)}">${d.statut}</span>
      </div>
      ${devisHtml}${payHtml}${prestHtml}
    </div>`;
}

function initTrackingMap(d) {
  const p = d.prestation;
  const el = document.getElementById(`trackMap-${p.id}`);
  if (!el || typeof L === 'undefined') return;
  const latD = d.geo ? d.geo.latDepart : 5.3572;
  const lngD = d.geo ? d.geo.lngDepart : -3.9522;
  const latA = d.geo ? d.geo.latArrivee : 5.3947;
  const lngA = d.geo ? d.geo.lngArrivee : -3.9874;
  const latT = p.positionGps ? p.positionGps.latitude : latD;
  const lngT = p.positionGps ? p.positionGps.longitude : lngD;

  const map = L.map(el).setView([latT, lngT], 13);
  L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', { attribution: '&copy; OpenStreetMap' }).addTo(map);
  L.circleMarker([latD, lngD], { radius: 8, color: '#17524E', fillColor: '#10B981', fillOpacity: 1 }).addTo(map).bindPopup('Départ');
  L.circleMarker([latA, lngA], { radius: 8, color: '#B87B42', fillColor: '#D2955A', fillOpacity: 1 }).addTo(map).bindPopup('Arrivée');
  L.polyline([[latD, lngD], [latA, lngA]], { color: '#17524E', weight: 3, dashArray: '6 6' }).addTo(map);
  const icon = L.divIcon({ html: truckPinHtml(), className: '', iconSize: [34, 34], iconAnchor: [17, 17] });
  const truckMarker = L.marker([latT, lngT], { icon }).addTo(map);
  map.fitBounds([[latD, lngD], [latA, lngA], [latT, lngT]], { padding: [30, 30] });
  trackingMaps[p.id] = { map, truckMarker };
}

async function decideDevis(devisId, accept) {
  try {
    const data = await clientApiFetch(`/client/devis/${devisId}/${accept ? 'accepter' : 'refuser'}`, { method: 'POST' });
    showToast(data.message);
    loadClientDossiers();
  } catch (err) {
    showToast(err.message, 'error');
  }
}

function openPayModal(resId, resRef, total, reste) {
  document.getElementById('payResId').value = resId;
  const acompte = Math.min(reste, Math.round(total * 0.30));
  document.getElementById('paySummary').innerHTML = `Réservation <strong>${resRef}</strong><br/>Reste à payer : <strong>${formatFcfa(reste)}</strong> (Acompte 30 % : ${formatFcfa(acompte)})`;
  document.getElementById('payModal').classList.add('open');
  toggleMobileMoneyFields();
}

function closePayModal() {
  document.getElementById('payModal').classList.remove('open');
}

function toggleMobileMoneyFields() {
  document.getElementById('mobileMoneyFields').classList.toggle('hidden', document.getElementById('payMode').value !== 'MOBILE_MONEY');
}

async function submitPayment(e) {
  e.preventDefault();
  try {
    const data = await clientApiFetch('/client/paiements', {
      method: 'POST',
      body: JSON.stringify({
        idReservation: document.getElementById('payResId').value,
        typeMontant: document.getElementById('payTypeMontant').value,
        modePaiement: document.getElementById('payMode').value,
        operateur: document.getElementById('payOperateur').value,
        otp: document.getElementById('payOtp').value
      })
    });
    closePayModal();
    showToast(data.message);
    loadClientDossiers();
  } catch (err) {
    showToast(err.message, 'error');
  }
}

function renderReclamations(recs, dossiers) {
  const sel = document.getElementById('recPrestationId');
  const prests = dossiers.filter(d => d.prestation).map(d => ({
    id: d.prestation.id,
    label: `${d.reference} - ${d.adresseDepart} → ${d.adresseArrivee}`
  }));
  sel.innerHTML = prests.length ? prests.map(p => `<option value="${p.id}">${p.label}</option>`).join('') : '<option value="">Aucune prestation</option>';
  const box = document.getElementById('reclamationsContainer');
  box.innerHTML = recs.length ? recs.map(r => `
    <div class="card" style="margin-bottom:12px;">
      <div style="display:flex;justify-content:space-between;"><strong>${r.reference} (${r.dateEnregistrement})</strong><span class="badge ${badgeClass(r.statut)}">${r.statut}</span></div>
      <p style="margin-top:6px;color:var(--text);">${r.description}</p>
      <div style="margin-top:4px;font-size:0.84rem;color:var(--primary-dark);"><strong>Réponse :</strong> ${r.commentaireTraitement || 'En attente.'}</div>
    </div>`).join('') : '<div class="card"><p>Aucune réclamation enregistrée.</p></div>';
}

async function submitReclamation(e) {
  e.preventDefault();
  const idPrestation = document.getElementById('recPrestationId').value;
  if (!idPrestation) { showToast('Aucune prestation associée.', 'error'); return; }
  try {
    const data = await clientApiFetch('/client/reclamations', {
      method: 'POST',
      body: JSON.stringify({ idPrestation, description: document.getElementById('recDescription').value })
    });
    document.getElementById('recDescription').value = '';
    showToast(data.message);
    loadClientDossiers();
  } catch (err) {
    showToast(err.message, 'error');
  }
}
