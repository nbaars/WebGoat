/*
 * GoatShop API console for Open Redirect Task 5 and 5b: calls GET /OpenRedirect/oauth/api/me with
 * the token the student caught on WebWolf, so they see what the stolen token gives access to.
 */
(function () {
  document.addEventListener('click', async function (event) {
    const button = event.target.closest('.goatshop-api-call');
    if (!button) return;
    const box = button.closest('.goatshop-api');
    const token = box.querySelector('.goatshop-api-token').value.trim();
    const output = box.querySelector('.goatshop-api-output');
    try {
      const response = await fetch(box.dataset.apiUrl, {
        headers: { Authorization: 'Bearer ' + token, Accept: 'application/json' },
        credentials: 'same-origin'
      });
      const body = await response.text();
      let pretty = body;
      try {
        pretty = JSON.stringify(JSON.parse(body), null, 2);
      } catch (e) {
        // not JSON, show as is
      }
      output.textContent = 'HTTP ' + response.status + '\n' + pretty;
    } catch (e) {
      output.textContent = 'Request failed: ' + e;
    }
  });
})();
