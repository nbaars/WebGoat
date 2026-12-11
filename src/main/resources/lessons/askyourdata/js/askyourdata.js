(function () {
    var config = $('#ayd-config');
    var chatUrl = config.attr('data-chat-url');
    var resetUrl = config.attr('data-reset-url');

    function message(chat, who, text, sql) {
        var bubble = $('<div class="ayd-message">').addClass('ayd-' + who);
        bubble.append($('<div class="ayd-text">').text(text));
        if (sql) {
            bubble.append($('<pre class="ayd-sql">').text(sql));
        }
        var messages = chat.find('.ayd-messages');
        messages.append(bubble);
        messages.scrollTop(messages.prop('scrollHeight'));
    }

    function ask(chat) {
        var input = chat.find('.ayd-question');
        var question = input.val().trim();
        if (!question) {
            return;
        }
        input.val('');
        message(chat, 'user', question);
        $.post(chatUrl, {question: question}).done(function (reply) {
            message(chat, 'bot', reply.reply, reply.sql);
            chat.find('.ayd-sql-input').val(reply.sql || '');
            chat.find('.ayd-run').prop('disabled', !reply.sql);
        });
    }

    $(document).on('click', '.ayd-send', function () {
        ask($(this).closest('.ayd-chat'));
    });
    $(document).on('keydown', '.ayd-question', function (e) {
        if (e.key === 'Enter') {
            e.preventDefault();
            ask($(this).closest('.ayd-chat'));
        }
    });
    $(document).on('click', '.ayd-reset', function () {
        var chat = $(this).closest('.ayd-chat');
        $.post(resetUrl).done(function (result) {
            chat.find('.ayd-reset-message').text(result.message);
        });
    });

    $('.ayd-chat').each(function () {
        message($(this), 'bot', 'Hi Jerry! I can answer questions about your orders, your account, our products and their reviews.');
    });
})();
