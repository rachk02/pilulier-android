/* Le menu du téléphone se referme quand on touche un de ses liens : sans cela, un lien vers une
   section de la même page laisse le menu ouvert par-dessus. Sans ce script, le menu marche quand même. */
document.querySelectorAll(".menu nav a").forEach(function (a) {
  a.addEventListener("click", function () { a.closest("details").removeAttribute("open"); });
});
