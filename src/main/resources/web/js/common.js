const API = (window.location.port === '8080' || window.location.port === '8081')
  ? '/api'
  : `${window.location.protocol === 'file:' ? 'http:' : window.location.protocol}//${window.location.hostname || 'localhost'}:8080/api`;

function getClientToken() {
  return localStorage.getItem('allocamion_client_token') || null;
}

function getCurrentClient() {
  try {
    return JSON.parse(localStorage.getItem('allocamion_client_user') || 'null');
  } catch (e) {
    return null;
  }
}

function saveClientSession(token, client) {
  localStorage.setItem('allocamion_client_token', token);
  localStorage.setItem('allocamion_client_user', JSON.stringify(client));
  renderNavbarAuth();
}

function logoutClient(redirectHome = true) {
  localStorage.removeItem('allocamion_client_token');
  localStorage.removeItem('allocamion_client_user');
  renderNavbarAuth();
  if (redirectHome) {
    playWebTruckTransition(
      'Déconnexion en cours...',
      'Fermeture sécurisée de votre espace ALLÔCAMION',
      true,
      2600,
      () => { window.location.href = 'index.html'; }
    );
  }
}

function formatFcfa(val) {
  return Math.round(Number(val || 0)).toLocaleString('fr-FR') + ' FCFA';
}

function showToast(msg, type = 'success') {
  const t = document.getElementById('toast');
  if (!t) return;
  t.textContent = msg;
  t.className = `toast show ${type}`;
  setTimeout(() => t.classList.remove('show'), 3600);
}

function renderNavbarAuth() {
  const guest = document.getElementById('navGuest');
  const logged = document.getElementById('navClient');
  const nameEl = document.getElementById('navClientName');
  const token = getClientToken();
  const user = getCurrentClient();
  if (guest) guest.classList.toggle('hidden', !!(token && user));
  if (logged) logged.classList.toggle('hidden', !(token && user));
  if (nameEl && user) nameEl.textContent = user.nomComplet;
}

async function clientApiFetch(path, options = {}) {
  const token = getClientToken();
  const headers = Object.assign({ 'Content-Type': 'application/json' }, options.headers || {});
  if (token) headers['Authorization'] = 'Bearer ' + token;
  const res = await fetch(API + path, Object.assign({}, options, { headers }));
  const data = await res.json();
  if (res.status === 401 || res.status === 403) {
    if (path === '/client/dossiers') logoutClient(false);
    throw new Error(data.error || 'Veuillez vous connecter.');
  }
  if (!res.ok) throw new Error(data.error || 'Erreur serveur');
  return data;
}

function badgeClass(st) {
  if (['ACCEPTEE', 'ACCEPTE', 'CONFIRMEE', 'PAYE', 'TERMINEE', 'RESOLUE'].includes(st)) return 'badge-ok';
  if (['DEVIS_ETABLI', 'EMIS', 'EN_COURS', 'EN_PREPARATION', 'PARTIELLEMENT_PAYE', 'EN_ATTENTE'].includes(st)) return 'badge-warn';
  if (['REFUSEE', 'REFUSE', 'ANNULEE', 'REJETEE', 'EXPIRE'].includes(st)) return 'badge-err';
  return 'badge-new';
}

function formatPhaseLabel(phase) {
  if (phase === 'APPROCHE_DEPART') return 'Approche vers le point de départ (collecte)';
  if (phase === 'CHARGEMENT') return 'Camion sur place - Chargement des affaires';
  return 'En route vers le point d\'arrivée (livraison)';
}

function haversineKm(lat1, lon1, lat2, lon2) {
  const R = 6371;
  const dLat = (lat2 - lat1) * Math.PI / 180;
  const dLon = (lon2 - lon1) * Math.PI / 180;
  const a = Math.sin(dLat / 2) ** 2 + Math.cos(lat1 * Math.PI / 180) * Math.cos(lat2 * Math.PI / 180) * Math.sin(dLon / 2) ** 2;
  return (R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a)) * 1.25).toFixed(1);
}

const SVG_ICONS = {
  truck: '<rect x="1" y="3" width="15" height="13" rx="1"/><polygon points="16 8 20 8 23 11 23 16 16 16 16 8"/><circle cx="5.5" cy="18.5" r="2.5"/><circle cx="18.5" cy="18.5" r="2.5"/>',
  calendar: '<rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/>',
  card: '<rect x="1" y="4" width="22" height="16" rx="2"/><line x1="1" y1="10" x2="23" y2="10"/>',
  key: '<path d="M21 2l-2 2m-7.61 7.61a5.5 5.5 0 1 1-7.778 7.778 5.5 5.5 0 0 1 7.777-7.777zm0 0L15.5 7.5m0 0l3 3L22 7l-3-3m-3.5 3.5L19 4"/>',
  share: '<circle cx="18" cy="5" r="3"/><circle cx="6" cy="12" r="3"/><circle cx="18" cy="19" r="3"/><line x1="8.59" y1="13.51" x2="15.42" y2="17.49"/><line x1="15.41" y1="6.51" x2="8.59" y2="10.49"/>',
  radio: '<circle cx="12" cy="12" r="2"/><path d="M16.24 7.76a6 6 0 0 1 0 8.49m-8.48-.01a6 6 0 0 1 0-8.49m11.31-2.82a10 10 0 0 1 0 14.14m-14.14 0a10 10 0 0 1 0-14.14"/>',
  pin: '<path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/>',
  clock: '<circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/>',
  phone: '<path d="M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72c.127.96.361 1.903.7 2.81a2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45c.907.339 1.85.573 2.81.7A2 2 0 0 1 22 16.92z"/>',
  nav: '<polygon points="3 11 22 2 13 21 11 13 3 11"/>',
  cash: '<rect x="2" y="6" width="20" height="12" rx="2"/><circle cx="12" cy="12" r="2"/><path d="M6 12h.01M18 12h.01"/>',
  check: '<polyline points="20 6 9 17 4 12"/>',
  alert: '<path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/>',
  box: '<path d="M21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16z"/><polyline points="3.27 6.96 12 12.01 20.73 6.96"/><line x1="12" y1="22.08" x2="12" y2="12"/>'
};

function iconSvg(name, size = 16) {
  const path = SVG_ICONS[name] || '';
  return `<svg class="ico" style="width:${size}px;height:${size}px;" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">${path}</svg>`;
}

function truckPinHtml() {
  return `<div style="width:34px;height:34px;border-radius:50%;background:#17524E;border:2.5px solid #D2955A;display:flex;align-items:center;justify-content:center;color:#fff;box-shadow:0 4px 12px rgba(0,0,0,0.35);">${iconSvg('truck', 18).replace('margin-right:5px;', '').replace('class="ico"', '')}</div>`;
}

function renderProFooter() {
  const footer = document.querySelector('footer.footer');
  if (!footer) return;
  footer.innerHTML = `
    <div class="container">
      <div class="footer-grid">
        <div>
          <img class="footer-brand-logo" src="images/logo_allocamion.jpg" alt="AllôCamion CI" />
          <p class="footer-desc">
            Plateforme ivoirienne de déménagement connecté pour particuliers et entreprises. Flotte contrôlée, équipes qualifiées et suivi GPS temps réel partout à Abidjan et en Côte d'Ivoire.
          </p>
          <div class="footer-socials">
            <a class="footer-social-btn" href="#" aria-label="Facebook" title="Facebook">
              <svg width="15" height="15" viewBox="0 0 24 24" fill="currentColor"><path d="M14 13.5h2.5l1-4H14v-2c0-1.03 0-2 2-2h1.5V2.14c-.326-.043-1.557-.14-2.857-.14C11.928 2 10 3.657 10 6.7v2.8H7v4h3V22h4v-8.5z"/></svg>
            </a>
            <a class="footer-social-btn" href="#" aria-label="Instagram" title="Instagram">
              <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="2" width="20" height="20" rx="5"/><circle cx="12" cy="12" r="4"/><circle cx="17.5" cy="6.5" r="1"/></svg>
            </a>
            <a class="footer-social-btn" href="#" aria-label="LinkedIn" title="LinkedIn">
              <svg width="15" height="15" viewBox="0 0 24 24" fill="currentColor"><path d="M6.94 5a2 2 0 1 1-4-.002 2 2 0 0 1 4 .002zM7 8.48H3V21h4V8.48zm6.32 0H9.34V21h3.94v-6.57c0-3.66 4.77-4 4.77 0V21H22v-7.93c0-6.17-7.06-5.94-8.72-2.91l.04-1.68z"/></svg>
            </a>
            <a class="footer-social-btn" href="https://wa.me/2250708112233" target="_blank" aria-label="WhatsApp" title="WhatsApp Business">
              <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.38 8.38 0 0 1-3.8-.9L3 21l1.9-5.7a8.38 8.38 0 0 1-.9-3.8 8.5 8.5 0 0 1 4.7-7.6 8.38 8.38 0 0 1 3.8-.9h.5a8.48 8.48 0 0 1 8 8v.5z"/></svg>
            </a>
          </div>
        </div>

        <div>
          <h4>Navigation</h4>
          <div class="footer-links">
            <a href="index.html">Accueil</a>
            <a href="services.html">Nos Services</a>
            <a href="tarifs.html">Zones &amp; Tarifs</a>
            <a href="commander.html">Commander</a>
            <a href="espace-client.html">Mon Espace Client</a>
          </div>
        </div>

        <div>
          <h4>Nos Prestations</h4>
          <div class="footer-links">
            <a href="services.html">Déménagement Particuliers</a>
            <a href="services.html">Transfert d'Entreprises</a>
            <a href="services.html">Emballage &amp; Cartons</a>
            <a href="services.html">Démontage &amp; Montage</a>
            <a href="tarifs.html">Simulateur de tarif FCFA</a>
          </div>
        </div>

        <div>
          <h4>Contact &amp; Horaires</h4>
          <div class="footer-contact-list">
            <div class="footer-contact-item">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/></svg>
              <span>Grand-Bassam, Côte d'Ivoire</span>
            </div>
            <div class="footer-contact-item">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72c.127.96.361 1.903.7 2.81a2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45c.907.339 1.85.573 2.81.7A2 2 0 0 1 22 16.92z"/></svg>
              <span>+225 27 22 00 11 22</span>
            </div>
            <div class="footer-contact-item">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.38 8.38 0 0 1-3.8-.9L3 21l1.9-5.7a8.38 8.38 0 0 1-.9-3.8 8.5 8.5 0 0 1 4.7-7.6 8.38 8.38 0 0 1 3.8-.9h.5a8.48 8.48 0 0 1 8 8v.5z"/></svg>
              <span>WhatsApp : +225 07 08 11 22 33</span>
            </div>
            <div class="footer-contact-item">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg>
              <span>contact@allocamion.ci</span>
            </div>
            <div class="footer-contact-item">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
              <span>Ouvert 7j/7 · 07h00 – 20h00</span>
            </div>
          </div>
        </div>
      </div>

      <div class="footer-pay-bar">
        <span class="footer-pay-label">Moyens de paiement acceptés</span>
        <div class="footer-pay-badges">
          <span class="pay-pill">Wave</span>
          <span class="pay-pill">Orange Money</span>
          <span class="pay-pill">MTN MoMo</span>
          <span class="pay-pill">Moov Money</span>
          <span class="pay-pill">Espèces</span>
        </div>
      </div>

      <div class="footer-bottom">
        <span>© 2026 <strong>ALLÔCAMION CI</strong> - Tous droits réservés · Grand-Bassam, Côte d'Ivoire</span>
        <div class="footer-legal">
          <a href="tarifs.html">Conditions tarifaires</a>
          <a href="espace-client.html">Confidentialité &amp; GPS</a>
          <a href="terrain.html">Espace Chauffeurs</a>
        </div>
      </div>
    </div>
  `;
}

let deferredInstallPrompt = null;
window.addEventListener('beforeinstallprompt', (e) => {
  e.preventDefault();
  deferredInstallPrompt = e;
});

async function triggerInstallApp() {
  if (deferredInstallPrompt) {
    deferredInstallPrompt.prompt();
    const { outcome } = await deferredInstallPrompt.userChoice;
    deferredInstallPrompt = null;
    if (outcome === 'accepted') {
      showToast('Application AllôCamion installée avec succès !');
      return;
    }
  }
  openInstallModal();
}

function openInstallModal() {
  let modal = document.getElementById('installAppModal');
  if (!modal) {
    modal = document.createElement('div');
    modal.id = 'installAppModal';
    modal.className = 'modal-backdrop';
    modal.innerHTML = `
      <div class="modal-card">
        <div class="modal-head">
          <h3 style="margin:0;color:var(--primary-dark);">Installer l'application AllôCamion</h3>
          <button class="modal-close" onclick="document.getElementById('installAppModal').classList.remove('open')">&times;</button>
        </div>
        <div style="display:flex;align-items:center;gap:14px;background:var(--primary-light);padding:14px;border-radius:12px;margin-bottom:16px;">
          <img src="images/logo_allocamion.jpg" alt="AllôCamion" style="height:48px;border-radius:10px;background:#fff;padding:4px 8px;" />
          <div>
            <strong style="color:var(--primary-dark);">AllôCamion App Web (PWA)</strong>
            <div style="font-size:0.84rem;color:var(--muted);">Commandez, payez et suivez votre camion GPS directement depuis votre écran d'accueil.</div>
          </div>
        </div>
        <ul class="check-list" style="margin-bottom:18px;">
          <li><strong>Android (Chrome)</strong> : Menu (⋮) → <em>Ajouter à l'écran d'accueil</em></li>
          <li><strong>iPhone (Safari)</strong> : Bouton <em>Partager</em> → <em>Sur l'écran d'accueil</em></li>
          <li><strong>Ordinateur (Chrome / Edge)</strong> : Cliquez sur l'icône d'installation dans la barre d'adresse</li>
        </ul>
        <div style="display:flex;gap:10px;flex-wrap:wrap;">
          <a class="btn btn-primary" style="flex:1;" href="app.html">Ouvrir l'App Client</a>
          <button class="btn btn-outline" onclick="document.getElementById('installAppModal').classList.remove('open')">Fermer</button>
        </div>
      </div>`;
    document.body.appendChild(modal);
  }
  modal.classList.add('open');
}

document.addEventListener('DOMContentLoaded', () => {
  renderNavbarAuth();
  renderProFooter();
  if (!document.getElementById('screenSplash') && typeof initWebTruckAnimations === 'function') {
    initWebTruckAnimations();
  }
});

/* =========================================================================
   MOTEUR D'ANIMATIONS CAMION WEB ALLÔCAMION
   ========================================================================= */
function buildAlloCamionTruckSvg() {
  return `
  <svg viewBox="0 0 156 76" width="100%" height="100%" xmlns="http://www.w3.org/2000/svg">
    <g class="ac-truck-body">
      <!-- Traits de vitesse -->
      <line x1="2" y1="24" x2="22" y2="24" stroke="#D2955A" stroke-width="2.6" stroke-linecap="round" opacity="0.85"/>
      <line x1="0" y1="36" x2="20" y2="36" stroke="#17524E" stroke-width="2.2" stroke-linecap="round" opacity="0.55"/>
      <circle class="ac-puff" cx="14" cy="54" r="5" fill="#99C4BC"/>
      <circle class="ac-puff" cx="5" cy="50" r="3.5" fill="#99C4BC"/>
      <!-- Faisceau phare -->
      <polygon points="136,44 155,38 155,54 136,49" fill="#FDE9A0" opacity="0.48"/>
      <!-- Remorque vert pétrole -->
      <rect x="24" y="10" width="76" height="46" rx="8" fill="#17524E"/>
      <rect x="24" y="40" width="76" height="7" fill="#D2955A"/>
      <!-- Cartons stylisés -->
      <rect x="36" y="21" width="14" height="14" rx="2.5" fill="#FDE9A0" opacity="0.95"/>
      <rect x="53" y="24" width="11" height="11" rx="2.5" fill="#E0F2EE" opacity="0.88"/>
      <!-- Châssis -->
      <rect x="26" y="53" width="108" height="6" rx="3" fill="#0F3B38"/>
      <!-- Cabine dorée -->
      <polygon points="102,22 124,22 134,36 136,55 102,55" fill="#D2955A"/>
      <polygon points="106,26 122,26 130,37 106,37" fill="#E6F7F4"/>
      <circle cx="134" cy="46" r="2.8" fill="#FEF08A"/>
    </g>
    <!-- Roue arrière -->
    <g class="ac-wheel" id="acWheelRear">
      <circle cx="44" cy="61" r="9.5" fill="#0F172A"/>
      <circle cx="44" cy="61" r="4.8" fill="#E2E8F0"/>
      <line x1="40" y1="61" x2="48" y2="61" stroke="#17524E" stroke-width="1.6"/>
      <line x1="44" y1="57" x2="44" y2="65" stroke="#17524E" stroke-width="1.6"/>
      <circle cx="44" cy="61" r="1.8" fill="#D2955A"/>
    </g>
    <!-- Roue avant -->
    <g class="ac-wheel" id="acWheelFront">
      <circle cx="118" cy="61" r="9.5" fill="#0F172A"/>
      <circle cx="118" cy="61" r="4.8" fill="#E2E8F0"/>
      <line x1="114" y1="61" x2="122" y2="61" stroke="#17524E" stroke-width="1.6"/>
      <line x1="118" y1="57" x2="118" y2="65" stroke="#17524E" stroke-width="1.6"/>
      <circle cx="118" cy="61" r="1.8" fill="#D2955A"/>
    </g>
  </svg>`;
}

function initWebTruckAnimations() {
  // 1. Mini-camion synchronisé au scroll en haut de chaque page
  const track = document.createElement('div');
  track.className = 'scroll-truck-track';
  track.innerHTML = `<div class="scroll-truck-fill" id="acScrollTruckFill"><div class="scroll-truck-icon">${buildAlloCamionTruckSvg()}</div></div>`;
  document.body.prepend(track);

  const fillEl = document.getElementById('acScrollTruckFill');
  const updateScrollTruck = () => {
    const docH = document.documentElement.scrollHeight - window.innerHeight;
    const pct = docH > 0 ? Math.min(100, Math.max(0, (window.scrollY / docH) * 100)) : 0;
    if (fillEl) fillEl.style.width = pct.toFixed(2) + '%';
  };
  window.addEventListener('scroll', updateScrollTruck, { passive: true });
  updateScrollTruck();

  // 2. Bandeau autoroute animé inséré sous le Hero (index) et au-dessus du Footer
  const createHighwayBand = (badgeText) => {
    const band = document.createElement('div');
    band.className = 'truck-highway-band';
    band.innerHTML = `
      <svg class="truck-highway-skyline" viewBox="0 0 800 54" preserveAspectRatio="none">
        <rect x="20" y="18" width="26" height="36" rx="2" fill="#17524E"/>
        <rect x="54" y="8" width="22" height="46" rx="2" fill="#17524E"/>
        <rect x="84" y="24" width="34" height="30" rx="2" fill="#17524E"/>
        <rect x="132" y="4" width="28" height="50" rx="2" fill="#17524E"/>
        <rect x="174" y="20" width="24" height="34" rx="2" fill="#17524E"/>
        <rect x="218" y="12" width="36" height="42" rx="2" fill="#17524E"/>
        <rect x="272" y="22" width="26" height="32" rx="2" fill="#17524E"/>
        <rect x="314" y="6" width="30" height="48" rx="2" fill="#17524E"/>
        <rect x="364" y="18" width="28" height="36" rx="2" fill="#17524E"/>
        <rect x="412" y="10" width="32" height="44" rx="2" fill="#17524E"/>
        <rect x="462" y="24" width="26" height="30" rx="2" fill="#17524E"/>
        <rect x="504" y="6" width="34" height="48" rx="2" fill="#17524E"/>
        <rect x="556" y="18" width="28" height="36" rx="2" fill="#17524E"/>
        <rect x="602" y="12" width="30" height="42" rx="2" fill="#17524E"/>
        <rect x="652" y="22" width="26" height="32" rx="2" fill="#17524E"/>
        <rect x="696" y="8" width="34" height="46" rx="2" fill="#17524E"/>
        <rect x="748" y="20" width="28" height="34" rx="2" fill="#17524E"/>
      </svg>
      <div class="truck-highway-asphalt"></div>
      <div class="truck-highway-dashes"></div>
      <div class="truck-highway-runner">${buildAlloCamionTruckSvg()}</div>
      <span class="truck-highway-label">${badgeText}</span>
    `;
    return band;
  };

  const hero = document.querySelector('section.hero');
  if (hero) {
    hero.insertAdjacentElement('afterend', createHighwayBand('Flotte ALLÔCAMION en circulation 7j/7 - Abidjan & CI'));
  } else {
    const footer = document.querySelector('footer.footer');
    if (footer) {
      footer.insertAdjacentElement('beforebegin', createHighwayBand('ALLÔCAMION CI - Suivi GPS en direct'));
    }
  }
}

/**
 * Transition plein écran synchronisée (aller gauche->droite ou retour droite->gauche).
 */
function playWebTruckTransition(title, subtitle, reverse = false, durationMs = 2600, onDone = null) {
  const overlay = document.createElement('div');
  overlay.className = 'ac-splash-overlay';
  overlay.innerHTML = `
    <div class="ac-splash-card">
      <div class="ac-splash-logo"><img src="images/logo_allocamion.jpg" alt="AllôCamion" /></div>
      <h3 class="ac-splash-title">${title}</h3>
      <p class="ac-splash-sub">${subtitle}</p>
      <div class="ac-splash-track" id="acSplashTrack">
        <div class="ac-splash-road" id="acSplashRoad"></div>
        <div class="ac-splash-truck" id="acSplashTruck">${buildAlloCamionTruckSvg()}</div>
      </div>
      <div class="ac-splash-bar-bg"><div class="ac-splash-bar-fill" id="acSplashFill"></div></div>
      <div class="ac-splash-meta">
        <span id="acSplashStep">${reverse ? 'Fermeture sécurisée...' : 'Chargement en cours...'}</span>
        <span class="ac-splash-pct" id="acSplashPct">0 %</span>
      </div>
    </div>
  `;
  document.body.appendChild(overlay);
  requestAnimationFrame(() => overlay.classList.add('visible'));

  const trackEl = overlay.querySelector('#acSplashTrack');
  const truckEl = overlay.querySelector('#acSplashTruck');
  const fillEl = overlay.querySelector('#acSplashFill');
  const pctEl = overlay.querySelector('#acSplashPct');
  const stepEl = overlay.querySelector('#acSplashStep');
  const wheels = overlay.querySelectorAll('.ac-wheel');
  const startTime = performance.now();

  const animate = (now) => {
    const raw = Math.min(1, (now - startTime) / durationMs);
    const t = raw < 0.5 ? 2 * raw * raw : 1 - Math.pow(-2 * raw + 2, 2) / 2;
    const trackW = trackEl.clientWidth || 600;
    const travel = Math.max(200, trackW - 156);
    const dx = t * travel;
    const x = reverse ? (travel - dx) : dx;
    const bounce = -Math.abs(Math.sin(dx * 0.08)) * 2.5;

    truckEl.style.transform = `translate(${x}px, ${bounce}px) scaleX(${reverse ? -1 : 1})`;
    const deg = (dx / 10) * (180 / Math.PI);
    wheels.forEach(w => { w.style.transform = `rotate(${deg}deg)`; });

    fillEl.style.width = (t * 100).toFixed(1) + '%';
    fillEl.style.marginLeft = reverse ? ((1 - t) * 100).toFixed(1) + '%' : '0%';
    const pct = Math.round(t * 100);
    pctEl.textContent = pct + ' %';
    if (pct >= 100) {
      stepEl.textContent = reverse ? 'Déconnecté ✓' : 'Prêt ! ✓';
    }

    if (raw < 1) {
      requestAnimationFrame(animate);
    } else {
      overlay.classList.remove('visible');
      setTimeout(() => {
        overlay.remove();
        if (typeof onDone === 'function') onDone();
      }, 240);
    }
  };
  requestAnimationFrame(animate);
}
