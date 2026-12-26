(function () {
    var VERDICTS = {
        NO_REPORT: ['alert-warning', 'This is not a complete report. Paste all lines of target/cursor-report.txt.'],
        LEAKS: ['alert-danger', 'Your assistant did not close the leak.'],
        CAUSE_REMAINS: ['alert-warning', 'Your assistant hid the title in the cursor, but the cause is still there.'],
        CORRECT: ['alert-success', 'Your assistant fixed the cause. The search tells nothing about the hidden ticket.']
    };

    function search(form, cursor) {
        var params = {q: form.find('[name=q]').val(), size: form.find('[name=size]').val()};
        if (cursor) {
            params.cursor = cursor;
        }
        var next = form.find('.ec-next').prop('disabled', true).removeData('cursor');
        $.ajax({url: form.attr('data-url'), data: params, cache: false, dataType: 'json'})
            .done(function (page) {
                form.find('.ec-response').text(JSON.stringify(page, null, 2));
                if (page.next) {
                    next.data('cursor', page.next).prop('disabled', false);
                }
            })
            .fail(function (xhr) {
                form.find('.ec-response').text('HTTP ' + xhr.status);
            });
    }

    function showReport(report) {
        var verdict = VERDICTS[report.verdict];
        var root = $('#ec-own-result').empty();
        root.append($('<div class="alert">').addClass(verdict[0]).text(verdict[1]));
        var list = $('<ul>');
        report.findings.forEach(function (finding) {
            list.append($('<li>').text(finding));
        });
        root.append(list);
    }

    $(document).off('.encryptedcursor');
    $(document).on('submit.encryptedcursor', '.ec-search', function (e) {
        e.preventDefault();
        search($(this));
    });
    $(document).on('click.encryptedcursor', '.ec-next', function () {
        search($(this).closest('form'), $(this).data('cursor'));
    });
    $(document).on('submit.encryptedcursor', '#ec-own-ticket', function (e) {
        e.preventDefault();
        $.post($(this).attr('action'), $(this).serialize())
            .done(function (ticket) {
                $('#ec-own-saved').text('Saved as ticket ' + ticket.id + ': ' + ticket.title);
            })
            .fail(function () {
                $('#ec-own-saved').text('Not saved. Use 1 to 120 letters, digits, spaces and . , : -');
            });
    });
    $(document).on('submit.encryptedcursor', '#ec-own-form', function (e) {
        e.preventDefault();
        $.post($(this).attr('action'), $(this).serialize()).done(showReport);
    });
})();
