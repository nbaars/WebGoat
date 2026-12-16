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
