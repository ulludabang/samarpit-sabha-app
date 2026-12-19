// ==============================================================================
// SAMARPIT IRANIWADI - Client-Side Progressive Enhancement
// ==============================================================================

(function () {
  'use strict';

  // 1. Auto-dismiss server flash toasts
  document.querySelectorAll('#toast-container .toast').forEach((t) => {
    setTimeout(() => {
      t.style.opacity = '0';
      setTimeout(() => t.remove(), 250);
    }, 3500);
  });

  // 2. Fallback for dialog[closedby="any"] in browsers lacking native closedBy support
  if (typeof HTMLDialogElement !== 'undefined' && !('closedBy' in HTMLDialogElement.prototype)) {
    const outside = (e, dialog) => {
      const r = dialog.getBoundingClientRect();
      return e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom;
    };
    document.querySelectorAll('dialog[closedby="any"]').forEach((dialog) => {
      let pressedOutside = false;
      dialog.addEventListener('pointerdown', (e) => {
        pressedOutside = outside(e, dialog);
      });
      dialog.addEventListener('pointerup', (e) => {
        if (pressedOutside && outside(e, dialog)) dialog.close();
      });
    });
  }

  // Reset dialog returnValue on close so stale values never leak
  document.querySelectorAll('dialog').forEach((dialog) => {
    dialog.addEventListener('close', () => {
      dialog.returnValue = '';
    });
  });

  // 3. Show/Hide Password toggles
  document.addEventListener('click', (e) => {
    const btn = e.target.closest('[data-toggle-password]');
    if (!btn) return;
    const input = document.getElementById(btn.dataset.togglePassword);
    if (!input) return;
    const isHidden = input.type === 'password';
    input.type = isHidden ? 'text' : 'password';
    btn.textContent = isHidden ? 'Hide' : 'Show';
    btn.setAttribute('aria-pressed', String(isHidden));
  });

  // 4. Generic dialog open/close triggers
  document.addEventListener('click', (e) => {
    const openBtn = e.target.closest('[data-open-dialog]');
    if (openBtn) {
      const dlg = document.getElementById(openBtn.dataset.openDialog);
      if (dlg && typeof dlg.showModal === 'function') {
        dlg.showModal();
      }
      return;
    }

    const closeBtn = e.target.closest('[data-close-dialog]');
    if (closeBtn) {
      const dlg = closeBtn.closest('dialog');
      if (dlg) dlg.close();
    }
  });

  // 5. Sabha Add / Edit Dialog population
  const sabhaDlg = document.getElementById('sabha-dialog');
  if (sabhaDlg) {
    const titleEl = document.getElementById('sabha-dialog-title');
    const idInput = document.getElementById('sabha-id');
    const dateInput = document.getElementById('sabha-date');
    const timeInput = document.getElementById('sabha-time');
    const topicInput = document.getElementById('sabha-topic');
    const hostInput = document.getElementById('sabha-host');
    const recapInput = document.getElementById('sabha-recap');
    const delWrap = document.getElementById('sabha-delete-wrap');
    const delIdInput = document.getElementById('sabha-delete-id');

    document.addEventListener('click', (e) => {
      const addBtn = e.target.closest('[data-act="addS"]');
      if (addBtn) {
        titleEl.textContent = 'Add New Sabha';
        idInput.value = '';
        dateInput.value = addBtn.dataset.today || '';
        if (timeInput) timeInput.value = '17:00';
        topicInput.value = '';
        hostInput.value = '';
        recapInput.value = '';
        if (delWrap) delWrap.style.display = 'none';
        sabhaDlg.showModal();
        return;
      }

      const editBtn = e.target.closest('[data-act="editS"]');
      if (editBtn) {
        titleEl.textContent = 'Edit Sabha';
        idInput.value = editBtn.dataset.id || '';
        dateInput.value = editBtn.dataset.date || '';
        if (timeInput) timeInput.value = editBtn.dataset.time || '';
        topicInput.value = editBtn.dataset.topic || '';
        hostInput.value = editBtn.dataset.host || '';
        recapInput.value = editBtn.dataset.recap || '';
        if (delWrap && delIdInput) {
          delIdInput.value = editBtn.dataset.id || '';
          delWrap.style.display = 'inline';
        }
        sabhaDlg.showModal();
      }
    });
  }

  // 6. Bhulku Add / Edit Dialog population
  const childDlg = document.getElementById('child-dialog');
  if (childDlg) {
    const titleEl = document.getElementById('child-dialog-title');
    const idInput = document.getElementById('child-id');
    const nameInput = document.getElementById('child-name');
    const clsInput = document.getElementById('child-cls');
    const ageInput = document.getElementById('child-age');
    const hobbyInput = document.getElementById('child-hobby');
    const phoneInput = document.getElementById('child-phone');
    const addressInput = document.getElementById('child-address');
    const foodInput = document.getElementById('child-food');
    const delWrap = document.getElementById('child-delete-wrap');
    const delIdInput = document.getElementById('child-delete-id');
    const delBtn = document.getElementById('child-delete-btn');

    document.addEventListener('click', (e) => {
      const addBtn = e.target.closest('[data-act="addC"]');
      if (addBtn) {
        titleEl.textContent = 'Add New Bhulku';
        idInput.value = '';
        nameInput.value = '';
        clsInput.value = '';
        ageInput.value = '';
        hobbyInput.value = '';
        phoneInput.value = '';
        addressInput.value = '';
        foodInput.value = '';
        if (delWrap) delWrap.style.display = 'none';
        childDlg.showModal();
        return;
      }

      const editBtn = e.target.closest('[data-act="editC"]');
      if (editBtn) {
        titleEl.textContent = 'Edit Bhulku';
        idInput.value = editBtn.dataset.id || '';
        nameInput.value = editBtn.dataset.name || '';
        clsInput.value = editBtn.dataset.cls || '';
        ageInput.value = editBtn.dataset.age || '';
        hobbyInput.value = editBtn.dataset.hobby || '';
        phoneInput.value = editBtn.dataset.phone || '';
        addressInput.value = editBtn.dataset.address || '';
        foodInput.value = editBtn.dataset.food || '';
        if (delWrap && delIdInput && delBtn) {
          delIdInput.value = editBtn.dataset.id || '';
          delWrap.style.display = 'inline';
          delete delBtn.dataset.sure;
          delBtn.textContent = 'Delete';
        }
        childDlg.showModal();
      }
    });
  }

  // 7. Double-tap delete confirmation inside dialogs
  document.addEventListener('click', (e) => {
    const btn = e.target.closest('[data-confirm-tap]');
    if (!btn) return;
    if (!btn.dataset.sure) {
      e.preventDefault();
      btn.dataset.sure = '1';
      btn.textContent = 'Tap again to confirm';
    }
  });

  // 8. Confirmation prompts on destructive forms
  document.addEventListener('submit', (e) => {
    const form = e.target.closest('form[data-confirm]');
    if (form && !window.confirm(form.dataset.confirm)) {
      e.preventDefault();
    }
  });

  // 9. Client-side instant filter for Bhulku Directory (progressive enhancement on top of server query)
  const searchInput = document.getElementById('q');
  const kidList = document.getElementById('kid-list');
  const noMatchEl = document.getElementById('kid-no-match');
  if (searchInput && kidList) {
    searchInput.addEventListener('input', () => {
      const term = searchInput.value.toLowerCase().trim();
      let visible = 0;
      kidList.querySelectorAll('[data-kid-search]').forEach((card) => {
        const hay = (card.dataset.kidSearch || '').toLowerCase();
        const show = !term || hay.includes(term);
        card.style.display = show ? '' : 'none';
        if (show) visible++;
      });
      if (noMatchEl) {
        noMatchEl.style.display = visible === 0 ? 'block' : 'none';
      }
    });
  }

  // 10. Sabha select auto-submit on Attendance page
  const sabhaSelect = document.getElementById('sel');
  if (sabhaSelect && sabhaSelect.form) {
    sabhaSelect.addEventListener('change', () => sabhaSelect.form.submit());
  }

  // 11. Liquid Glass specular pointer sheen on cards & KPI tiles
  if (!window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
    document.addEventListener('pointermove', (e) => {
      const el = e.target.closest('.card, .kpi-tile');
      if (!el) return;
      const r = el.getBoundingClientRect();
      el.style.setProperty('--mx', (e.clientX - r.left) + 'px');
      el.style.setProperty('--my', (e.clientY - r.top) + 'px');
    }, { passive: true });
  }
})();
