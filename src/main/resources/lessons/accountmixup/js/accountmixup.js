(function () {
    var base = $('#am-config').attr('data-base');

    function bearer(selector) {
        var token = ($(selector).val() || '').trim().replace(/^Bearer\s+/i, '');
        return token ? {Authorization: 'Bearer ' + token} : {};
    }

    webgoat.customjs.amDeleteHeaders = function () {
        return bearer('#am-delete-token');
    };

    function show(browser, address, elements) {
        browser.find('.am-address').text(address);
        browser.find('.am-screen').empty().append(elements);
    }

    function connectButton(label) {
        return $('<button type="button" class="btn btn-primary am-connect">').text(label);
    }

    function showSettings(browser) {
        show(browser, 'https://goatdesk.example/settings', [
            $('<p>').text('GoatDesk settings. You are logged in as yourself. Tracker is not connected.'),
            connectButton('Connect Tracker')
        ]);
    }

    function showConsent(browser, state, initial) {
        show(browser, 'https://tracker.example/authorize?client_id=goatdesk&state=' + state, [
            $('<p>').append($('<span class="am-avatar">').text(initial)),
            $('<p>').text('GoatDesk wants to read and create issues in your Tracker account.'),
            $('<button type="button" class="btn btn-primary am-allow">').text('Allow').data('state', state)
        ]);
    }

    function showRedirect(browser, callback) {
        show(browser, 'https://tracker.example/authorized', [
            $('<p>').text('Access granted. Tracker sends you back to GoatDesk with this link:'),
            $('<a class="am-return">').attr('href', callback).text('Return to GoatDesk')
        ]);
    }

    function showResult(browser, callback, data) {
        var elements = [
            $('<p>').text(data.message),
            connectButton(data.connected ? 'Connect again' : 'Start again')
        ];
        if (data.connected) {
            elements.splice(1, 0, $('<p>').append(
                document.createTextNode('Token that GoatDesk stored for you: '),
                $('<code class="am-token">').text(data.access_token)));
        }
        show(browser, callback, elements);
    }

    $('.am-browser').each(function () {
        showSettings($(this));
    });

    $(document).off('.accountmixup');
    $(document).on('click.accountmixup', '.am-connect', function () {
        var browser = $(this).closest('.am-browser');
        $.post(base + '/goatdesk/connect').done(function (flow) {
            $.get(base + '/tracker/consent', {browser: browser.attr('data-browser')}).done(function (page) {
                showConsent(browser, flow.state, page.initial);
            });
        });
    });
    $(document).on('click.accountmixup', '.am-allow', function () {
        var browser = $(this).closest('.am-browser');
        $.post(base + '/tracker/authorize', {
            browser: browser.attr('data-browser'),
            state: $(this).data('state')
        }).done(function (data) {
            showRedirect(browser, new URL(data.callback, window.location.href).href);
        });
    });
    $(document).on('click.accountmixup', '.am-return', function (event) {
        event.preventDefault();
        var browser = $(this).closest('.am-browser');
        var callback = $(this).attr('href');
        $.ajax({url: callback, cache: false}).done(function (data) {
            showResult(browser, callback, data);
        });
    });
    $(document).on('click.accountmixup', '#am-call-me', function () {
        $.ajax({url: base + '/tracker/me', headers: bearer('#am-me-token'), cache: false}).done(function (data) {
            $('#am-me-response').text(JSON.stringify(data, null, 2));
        });
    });
    $(document).on('click.accountmixup', '#am-send', function () {
        $.post(base + '/tom/open', {link: $('#am-link').val()}).done(function (data) {
            $('#am-tom-response').text(data.message);
        });
    });
    $(document).on('click.accountmixup', '#am-load-issues', function () {
        $.ajax({url: base + '/tracker/issues', cache: false}).done(function (issues) {
            var body = $('<tbody>');
            issues.forEach(function (issue) {
                body.append($('<tr>').append(
                    $('<td>').text(issue.id), $('<td>').text(issue.title), $('<td>').text(issue.description)));
            });
            $('#am-issues').empty().append($('<table class="table table-sm">').append(body));
        });
    });
})();
