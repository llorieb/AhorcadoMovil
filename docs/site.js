(() => {
  // GitHub Pages will normally be served as:
  // https://OWNER.github.io/REPOSITORY/
  // We derive the repository link automatically.
  const host = window.location.hostname;
  const pathParts = window.location.pathname.split("/").filter(Boolean);

  let repoUrl = "#";

  if (host.endsWith(".github.io") && pathParts.length > 0) {
    const owner = host.replace(".github.io", "");
    const repo = pathParts[0];
    repoUrl = `https://github.com/${owner}/${repo}`;
  }

  const repoLink = document.getElementById("repoLink");
  if (repoLink && repoUrl !== "#") {
    repoLink.href = repoUrl;
  }
})();
