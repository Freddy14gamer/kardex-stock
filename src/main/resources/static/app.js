const $ = selector => document.querySelector(selector);
const base = '/api/products';
let products = [];
let selected, reference;

async function request(url, data) {
  const response = await fetch(url, data && {
    method: 'POST', headers: {'Content-Type': 'application/json'}, body: JSON.stringify(data)
  });
  if (!response.ok) {
    throw new Error(response.status === 409
      ? 'Verifica el saldo o si el código ya existe.' : 'Revisa los datos y vuelve a intentarlo.');
  }
  if (response.status !== 201) return response.json();
}

function render() {
  const query = $('#query').value.toLowerCase();
  const rows = $('tbody');
  rows.replaceChildren();
  for (const p of products) {
    const low = p.stock <= p.minimum;
    if ($('#pending').checked && !low) continue;
    if (!(p.name + ' ' + p.sku).toLowerCase().includes(query)) continue;
    const row = rows.insertRow();
    for (const value of [p.sku, p.name, p.stock, p.minimum]) row.insertCell().textContent = value;
    const tag = document.createElement('mark');
    tag.textContent = low ? 'Reponer' : 'Disponible';
    if (low) tag.className = 'low';
    row.insertCell().append(tag);
    const button = document.createElement('button');
    button.textContent = 'Movimientos →';
    button.onclick = () => openHistory(p);
    row.insertCell().append(button);
  }
  $('#empty').hidden = rows.rows.length > 0;
  $('#empty').textContent = products.length ? 'Sin coincidencias.' : 'Agrega un producto para comenzar.';
}

async function refresh() {
  products = await request(base);
  $('#count').textContent = products.length;
  $('#total').textContent = products.reduce((sum,p) => sum + p.stock, 0);
  $('#low').textContent = products.filter(p => p.stock <= p.minimum).length;
  render();
}

async function openHistory(p) {
  selected = p.sku;
  reference = crypto.randomUUID();
  $('#movement h2').textContent = p.name + ' · ' + p.stock;
  $('ol').replaceChildren();
  $('#movement form').reset();
  $('#movement p').textContent = '';
  $('#movement').showModal();
  try {
    const history = await request(base + '/' + selected + '/movements');
    if (selected !== p.sku) return;
    for (const item of history) {
      const li = document.createElement('li');
      li.textContent = new Date(item.createdAt).toLocaleString('es-PE') + '  ·  ' +
        (item.delta > 0 ? '+' : '') + item.delta + '  →  ' + item.balance;
      $('ol').append(li);
    }
  } catch (e) { $('#movement p').textContent = e.message; }
}

$('#query').oninput = $('#pending').onchange = render;
$('#add').onclick = () => {
  $('#newItem form').reset();
  $('#newItem p').textContent = '';
  $('#newItem').showModal();
};
for (const dialog of document.querySelectorAll('dialog')) {
  dialog.querySelector('.close').onclick = () => dialog.close();
  dialog.querySelector('form').onsubmit = async event => {
    event.preventDefault();
    const form = event.currentTarget;
    const data = Object.fromEntries(new FormData(form));
    const submit = form.querySelector('button');
    submit.disabled = true;
    try {
      if (dialog.id === 'newItem') await request(base, {...data, minimum: Number(data.minimum)});
      else await request(base + '/' + selected + '/movements', {delta: data.sign * data.units, reference});
      dialog.close();
      await refresh().catch(() => $('#status').textContent = 'Guardado. Recarga para actualizar.');
    } catch (e) { dialog.querySelector('p').textContent = e.message; }
    finally { submit.disabled = false; }
  };
}
refresh().catch(() => $('#status').textContent = 'No se pudo cargar el inventario.');
