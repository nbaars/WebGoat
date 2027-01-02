// Secure defaults you opt out of: the XML import sends the textarea as the request body.
webgoat.customjs.sdBlogXml = function () {
    return document.getElementById('sd-xml').value;
};

(function () {
    var config = document.getElementById('sd-config');
    var target = document.getElementById('sd-token-location');
    if (!config || !target) {
        return;
    }
    fetch(config.dataset.tokenUrl, {credentials: 'same-origin', headers: {'Accept': 'application/json'}})
        .then(function (response) { return response.json(); })
        .then(function (data) { target.textContent = data.url; })
        .catch(function () { target.textContent = '(could not load the location)'; });
})();

// A copy button on every prompt of the "Does your AI assistant catch it?" page.
document.querySelectorAll('.listingblock.sd-prompt').forEach(function (block) {
    var pre = block.querySelector('pre');
    if (!pre || block.querySelector('.sd-copy')) {
        return;
    }
    var button = document.createElement('button');
    button.type = 'button';
    button.className = 'btn btn-sm btn-outline-secondary sd-copy';
    button.innerHTML = '<i class="bi bi-clipboard" aria-hidden="true"></i> Copy prompt';
    button.addEventListener('click', function () {
        var done = function () {
            button.innerHTML = '<i class="bi bi-check-lg" aria-hidden="true"></i> Copied';
            setTimeout(function () {
                button.innerHTML = '<i class="bi bi-clipboard" aria-hidden="true"></i> Copy prompt';
            }, 2000);
        };
        if (navigator.clipboard && window.isSecureContext) {
            navigator.clipboard.writeText(pre.textContent).then(done);
        } else {
            var area = document.createElement('textarea');
            area.value = pre.textContent;
            document.body.appendChild(area);
            area.select();
            document.execCommand('copy');
            document.body.removeChild(area);
            done();
        }
    });
    block.insertBefore(button, block.firstChild);
});
