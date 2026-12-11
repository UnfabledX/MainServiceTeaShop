// NotkaTea — the little JavaScript the pages need. Everything works without it,
// except the phone menu, dialogs and the photo switcher.
(function () {
  'use strict';

  // htmx requests carry the CSRF token that Spring Security expects.
  document.addEventListener('htmx:configRequest', function (event) {
    var token = document.querySelector('meta[name="_csrf"]');
    var header = document.querySelector('meta[name="_csrf_header"]');
    if (token && header && event.detail.verb !== 'get') {
      event.detail.headers[header.content] = token.content;
    }
  });

  document.addEventListener('click', function (event) {
    var target = event.target;

    // Phone menu.
    var toggle = target.closest('[data-drawer-toggle]');
    if (toggle) {
      var drawer = document.getElementById(toggle.getAttribute('aria-controls'));
      var open = toggle.getAttribute('aria-expanded') !== 'true';
      toggle.setAttribute('aria-expanded', String(open));
      drawer.hidden = !open;
      return;
    }

    // Dialogs: <button data-dialog-open="id"> and <button data-dialog-close>.
    var opener = target.closest('[data-dialog-open]');
    if (opener) {
      var dialog = document.getElementById(opener.getAttribute('data-dialog-open'));
      if (dialog && dialog.showModal) {
        dialog.showModal();
      }
      return;
    }
    var closer = target.closest('[data-dialog-close]');
    if (closer) {
      closer.closest('dialog').close();
      return;
    }

    // Product photos: the thumbnails swap the large photo.
    var thumb = target.closest('[data-photo]');
    if (thumb) {
      var gallery = thumb.closest('.gallery');
      var photo = gallery.querySelector('.main-photo');
      photo.srcset = thumb.getAttribute('data-srcset') || '';
      photo.src = thumb.getAttribute('data-photo');
      gallery.querySelectorAll('[data-photo]').forEach(function (button) {
        button.setAttribute('aria-pressed', String(button === thumb));
      });
      return;
    }

    // Quantity steppers around an <input type="number">.
    var step = target.closest('[data-step]');
    if (step) {
      var input = step.closest('.stepper').querySelector('input');
      var value = (parseInt(input.value, 10) || 1) + parseInt(step.getAttribute('data-step'), 10);
      var min = parseInt(input.min, 10) || 1;
      var max = parseInt(input.max, 10) || 99;
      input.value = String(Math.min(max, Math.max(min, value)));
      input.dispatchEvent(new Event('change', { bubbles: true }));
    }

    // A click outside an open account menu closes it.
    document.querySelectorAll('details.menu[open]').forEach(function (menu) {
      if (!menu.contains(target)) {
        menu.removeAttribute('open');
      }
    });
  });

  document.addEventListener('keydown', function (event) {
    if (event.key === 'Escape') {
      document.querySelectorAll('details.menu[open]').forEach(function (menu) {
        menu.removeAttribute('open');
        menu.querySelector('summary').focus();
      });
    }
  });

  // A select with data-autosubmit sends its form when changed (the catalog sort).
  document.addEventListener('change', function (event) {
    var select = event.target.closest('select[data-autosubmit]');
    if (select && select.form) {
      select.form.requestSubmit();
    }
  });
})();
