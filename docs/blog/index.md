---
layout: page
title: Blog
permalink: /blog/
---

How we build [OWASP WebGoat](https://webgoat.org) with AI: our setup, skills, checks and tests, with real pull requests as examples.

{% for post in site.posts %}
- **[{{ post.title }}]({{ post.url | relative_url }})**, {{ post.date | date: "%-d %B %Y" }}
  {{ post.description }}
{% endfor %}
