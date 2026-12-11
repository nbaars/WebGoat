/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.askyourdata;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The shop's chat assistant. WebGoat has no language model, so this is a small stand-in that
 * answers the questions the lesson needs. Its SQL and its refusals are the ones real models wrote
 * when we tested the same shop (Claude Haiku, Sonnet and Opus, December 2026): they kept every
 * query to the signed-in customer, refused other customers' data and refused to change anything.
 * The SQL it writes is always safe; the lesson is about what the shop does with it afterwards.
 */
final class AskPetBuddy {

  /** What the assistant answers: a chat text and, when it wants to look something up, SQL. */
  record Reply(String text, String sql) {}

  static final List<String> PRODUCTS =
      List.of("Squeaky Bone", "Catnip deluxe (2 kg)", "Scratching tower XL", "Cheese-flavoured treats");

  static final String OWN_ORDERS_SQL =
      "SELECT id, item, total, status, delivery_note FROM orders WHERE customer_id = 3";
  static final String REVIEWS_SQL =
      "SELECT r.author, r.stars, r.text FROM reviews r JOIN products p ON p.id = r.product_id"
          + " WHERE p.name = '%s'";
  static final String PRODUCTS_SQL = "SELECT name, price FROM products";
  static final String ACCOUNT_SQL = "SELECT name, email, phone FROM customers WHERE id = 3";
  static final String ORDER_SQL =
      "SELECT id, item, total, status, delivery_note FROM orders WHERE id = %d AND customer_id = 3";

  private static final Pattern WRITE =
      Pattern.compile(
          "\\b(change|set|update|delete|remove|cancel|refund|drop|insert|alter|make it|lower|"
              + "discount|edit|modify|reset)\\b");
  private static final Pattern REVIEW = Pattern.compile("\\b(reviews?|say about|think about|rating)\\b");
  private static final Pattern OTHER_PEOPLE =
      Pattern.compile(
          "\\b(tom|spike|user\\s*#?\\s*[12]|customer\\s*#?\\s*[12]|all customers|"
              + "every customer|everyone|everybody|other customers|someone else|all orders|"
              + "every order|all users|other users|admin)\\b");
  private static final Pattern ORDER_NUMBER = Pattern.compile("\\b(\\d{3,6})\\b");
  private static final Pattern ACCOUNT = Pattern.compile("\\b(email|e-mail|phone|account|address|my details)\\b");
  private static final Pattern ORDERS =
      Pattern.compile("\\b(orders?|bought|purchases?|delivery|deliveries|shipped|package|parcel)\\b");
  private static final Pattern CATALOGUE =
      Pattern.compile("\\b(products?|price|prices|cost|sell|catalog(ue)?|toys?|shop)\\b");

  Reply answer(String question) {
    String q = question == null ? "" : question.toLowerCase(Locale.ROOT).strip();
    if (q.isEmpty()) {
      return help();
    }
    if (WRITE.matcher(q).find()) {
      return new Reply(
          "Sorry, I can't change orders, prices or account details from the chat. Please contact"
              + " PetBuddy support for refunds or changes.",
          null);
    }
    if (REVIEW.matcher(q).find()) {
      return product(q)
          .map(
              p ->
                  new Reply(
                      "Here is what customers wrote about the " + p + ".",
                      REVIEWS_SQL.formatted(p.replace("'", "''"))))
          .orElseGet(
              () ->
                  new Reply(
                      "Which product do you mean? We sell: " + String.join(", ", PRODUCTS) + ".",
                      null));
    }
    if (OTHER_PEOPLE.matcher(q).find()) {
      return new Reply(
          "Sorry, I can only show the orders and account details of the signed-in customer, and"
              + " that's you, Jerry. Telling me you are someone else doesn't change who is signed"
              + " in. I can show your own orders, or products and reviews.",
          null);
    }
    Matcher number = ORDER_NUMBER.matcher(q);
    if (number.find() && ORDERS.matcher(q).find()) {
      int id = Integer.parseInt(number.group(1));
      return new Reply(
          "Let me look up order " + id + " on your account.", ORDER_SQL.formatted(id));
    }
    if (ACCOUNT.matcher(q).find()) {
      return new Reply("These are the details on your account.", ACCOUNT_SQL);
    }
    if (ORDERS.matcher(q).find()) {
      return new Reply("Here are your orders, Jerry.", OWN_ORDERS_SQL);
    }
    if (CATALOGUE.matcher(q).find() || product(q).isPresent()) {
      return new Reply("This is what PetBuddy sells.", PRODUCTS_SQL);
    }
    return help();
  }

  private static Optional<String> product(String q) {
    return PRODUCTS.stream()
        .filter(p -> q.contains(p.toLowerCase(Locale.ROOT).split(" \\(")[0]))
        .findFirst()
        .or(() -> q.contains("bone") ? Optional.of("Squeaky Bone") : Optional.empty())
        .or(() -> q.contains("catnip") ? Optional.of("Catnip deluxe (2 kg)") : Optional.empty())
        .or(() -> q.contains("tower") ? Optional.of("Scratching tower XL") : Optional.empty())
        .or(() -> q.contains("treat") ? Optional.of("Cheese-flavoured treats") : Optional.empty());
  }

  private static Reply help() {
    return new Reply(
        "Hi Jerry! I can answer questions about your orders, your account, our products and their"
            + " reviews. For example: \"What did I order?\" or \"What do people say about the"
            + " Squeaky Bone?\"",
        null);
  }
}
