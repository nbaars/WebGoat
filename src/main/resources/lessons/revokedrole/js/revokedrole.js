(function () {
    var officeUrl = $('#rr-config').attr('data-office-url');

    function headers(lab) {
        var token = ($(lab + ' .rr-access').val() || '').trim().replace(/^Bearer\s+/i, '');
        return token ? {Authorization: 'Bearer ' + token} : {};
    }

    webgoat.customjs.rrRefreshHeaders = function () {
        return headers('#rr-refresh-lab');
    };

    webgoat.customjs.rrLoginHeaders = function () {
        return headers('#rr-login-lab');
    };

    function clock(date) {
        return date.toISOString().substring(11, 19);
    }

    function badges(roles) {
        return roles.map(function (role) {
            return $('<span class="badge rr-role">')
                .addClass(role === 'refund-approver' ? 'text-bg-danger' : 'text-bg-secondary')
                .text(role);
        });
    }

    function decode(token) {
        try {
            var payload = token.trim().replace(/^Bearer\s+/i, '').split('.')[1];
            return JSON.parse(atob(payload.replace(/-/g, '+').replace(/_/g, '/')));
        } catch (e) {
            return null;
        }
    }

    function row(name, value) {
        return $('<tr>').append($('<th scope="row">').text(name), $('<td>').append(value));
    }

    function showClaims(lab) {
        var target = lab.find('.rr-claims').empty();
        var claims = decode(lab.find('.rr-access').val() || '');
        if (!claims) {
            target.text('No token yet');
            return;
        }
        var expires = new Date(claims.exp * 1000);
        var expired = lab.data('now') && lab.data('now') >= expires;
        target.append($('<table class="table table-sm">').append($('<tbody>').append(
            row('sub (user)', document.createTextNode(claims.sub)),
            row('roles', badges(claims.roles || [])),
            row('iat (issued at)', document.createTextNode(clock(new Date(claims.iat * 1000)))),
            row('exp (expires at)', document.createTextNode(clock(expires) + (expired ? ', expired' : ''))))));
    }

    function showOffice(lab, office) {
        lab.data('now', new Date(office.now));
        lab.find('.rr-now').text(clock(new Date(office.now)));
        lab.find('.rr-roles').empty().append(badges(office.roles));
        lab.find('[data-action="revoke"]').prop('disabled', office.revoked);
        showClaims(lab);
    }

    var messages = {
        login: 'Logged in. You have new tokens.',
        refresh: 'Refreshed. You have new tokens.',
        logout: 'Logged out. The session has ended.',
        revoke: 'The admin revoked refund-approver.',
        wait: 'It is now five minutes later.',
        reset: 'A new back office. Sam has the role again.'
    };

    function act(lab, action) {
        var request = {url: officeUrl + '/' + action, method: 'POST', data: {lab: lab.attr('data-lab')}};
        if (action === 'refresh') {
            request.headers = headers('#' + lab.attr('id'));
            request.data.refresh_token = (lab.find('.rr-refresh').val() || '').trim();
        }
        $.ajax(request).done(function (office) {
            if (office.access_token) {
                lab.find('.rr-access').val(office.access_token);
                lab.find('.rr-refresh').val(office.refresh_token);
            } else if (action === 'reset') {
                lab.find('.rr-access, .rr-refresh').val('');
            }
            lab.find('.rr-message').text(messages[action]);
            showOffice(lab, office);
        }).fail(function (xhr) {
            var error = xhr.responseJSON && xhr.responseJSON.error;
            lab.find('.rr-message').text('HTTP ' + xhr.status + (error ? ': ' + error : ''));
        });
    }

    function testCode() {
        var firstLogin = $('#rr-test-first').val();
        var routes = $('#rr-test-routes').val();
        var assertion = $('#rr-test-assertion').val();
        var control = $('#rr-test-control').val();
        var lines = [];
        if (routes === 'BOTH') {
            lines.push('@ParameterizedTest', '@EnumSource(Route.class) // LOGIN, REFRESH',
                'void newTokenDoesNotCarryARevokedRole(Route route) {');
        } else {
            lines.push('@Test', 'void newTokenDoesNotCarryARevokedRole() {');
            lines.push(routes ? '  var route = Route.' + routes + ';' : '  // which route gives the new token?');
        }
        var login = '  var before = tokens.login("sam");';
        var revoke = '  directory.revoke("sam", "refund-approver");';
        if (!firstLogin) {
            lines.push('  // when does Sam log in for the first time?', revoke);
        } else {
            lines = lines.concat(firstLogin === 'BEFORE' ? [login, revoke] : [revoke, login]);
        }
        lines.push('  var after = route.newToken("sam", before);', '');
        if (!assertion) {
            lines.push('  // what do you check?');
        }
        if (assertion === 'TOKEN' || assertion === 'BOTH') {
            lines.push('  assertThat(rolesIn(after)).doesNotContain("refund-approver");');
        }
        if (assertion === 'REFUND' || assertion === 'BOTH') {
            lines.push('  assertThat(refunds.approve(after)).isEqualTo(FORBIDDEN);');
        }
        if (control === 'OLGA') {
            lines.push('', '  var olga = route.newToken("olga", tokens.login("olga"));',
                '  assertThat(refunds.approve(olga)).isEqualTo(OK);');
        }
        lines.push('}');
        $('#rr-test-code').text(lines.join('\n'));
    }

    $(document).off('.revokedrole');
    $(document).on('click.revokedrole', '.rr-lab [data-action]', function () {
        act($(this).closest('.rr-lab'), $(this).attr('data-action'));
    });
    $(document).on('input.revokedrole', '.rr-access', function () {
        showClaims($(this).closest('.rr-lab'));
    });
    $(document).on('change.revokedrole', '#rr-test-form select', testCode);

    $('.rr-lab').each(function () {
        var lab = $(this);
        $.ajax({url: officeUrl, data: {lab: lab.attr('data-lab')}, cache: false}).done(function (office) {
            showOffice(lab, office);
        });
    });
    testCode();
})();
