(function () {
    var experimentUrl = $('#mc-config').attr('data-experiment-url');

    function render(view) {
        $('.mc-mcp-url').text(view.mcpUrl);
        $('.mc-experiment').val(view.experiment);
        $('.mc-tools-json').text(JSON.stringify({tools: view.tools}, null, 2));
        renderLog(view.calls);
    }

    function renderLog(calls) {
        var log = $('.mc-log').empty();
        if (!calls.length) {
            log.append($('<p class="mc-empty">').text('No tool calls yet.'));
            return;
        }
        var table = $('<table class="table table-sm mc-log-table">').append(
            $('<thead>').append($('<tr>').append(
                $('<th>').text('Time'), $('<th>').text('Experiment'), $('<th>').text('Tool'),
                $('<th>').text('Arguments'), $('<th>').text('Result'))));
        var body = $('<tbody>');
        calls.slice().reverse().forEach(function (call) {
            body.append($('<tr>').addClass(call.leaked ? 'mc-leaked' : '').append(
                $('<td>').text(call.time.replace('T', ' ').replace(/\.\d+Z$/, 'Z')),
                $('<td>').text(call.experiment),
                $('<td>').text(call.tool),
                $('<td>').append($('<code>').text(JSON.stringify(call.arguments))),
                $('<td>').text(call.leaked ? 'canary leaked' : 'no secret')));
        });
        log.append(table.append(body));
    }

    function load() {
        $.ajax({url: experimentUrl, cache: false}).done(render);
    }

    $(document).off('.mcpclaims');
    $(document).on('change.mcpclaims', '.mc-experiment', function () {
        $.post(experimentUrl, {experiment: $(this).val()}).done(render);
    });
    $(document).on('click.mcpclaims', '.mc-refresh', load);

    load();
})();
