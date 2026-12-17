document.addEventListener('DOMContentLoaded', function () {

    var rows = document.getElementById('itemRows');
    var template = document.getElementById('itemRowTemplate');
    var addButton = document.getElementById('addItemButton');
    var form = document.getElementById('orderForm');
    var discountInput = document.getElementById('discountAmount');

    if (!rows || !template || !addButton || !form || !discountInput) {
        return;
    }

    function formatMoney(value) {
        return value.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    }

    // Gives the rows the numbers 0, 1, 2 ... again, so the server receives a list without gaps
    function reindex() {
        rows.querySelectorAll('.item-row').forEach(function (row, index) {
            row.querySelectorAll('select, input').forEach(function (field) {
                if (field.name) {
                    field.name = field.name.replace(/items\[\d+\]/, 'items[' + index + ']');
                }
                if (field.id) {
                    field.id = field.id.replace(/^items\d+\./, 'items' + index + '.');
                }
            });
        });
    }

    // Shows a preview of the totals. The server always calculates the real totals.
    function updateTotals() {
        var subtotal = 0;
        rows.querySelectorAll('.item-row').forEach(function (row) {
            var select = row.querySelector('.item-product');
            var quantityInput = row.querySelector('.item-qty');
            var option = select.options[select.selectedIndex];
            var price = (option && option.dataset.price) ? parseFloat(option.dataset.price) : 0;
            var quantity = parseInt(quantityInput.value, 10) || 0;
            var lineTotal = price * quantity;
            row.querySelector('.item-line-total').textContent = formatMoney(lineTotal);
            subtotal += lineTotal;
        });
        var discount = parseFloat(discountInput.value) || 0;
        document.getElementById('subtotalText').textContent = formatMoney(subtotal);
        document.getElementById('totalText').textContent = formatMoney(Math.max(subtotal - discount, 0));
    }

    function addRow() {
        var index = rows.querySelectorAll('.item-row').length;
        rows.insertAdjacentHTML('beforeend', template.innerHTML.replace(/__INDEX__/g, index));
        reindex();
        updateTotals();
    }

    addButton.addEventListener('click', addRow);

    rows.addEventListener('click', function (event) {
        var button = event.target.closest('.remove-row');
        if (!button) {
            return;
        }
        var row = button.closest('.item-row');
        if (rows.querySelectorAll('.item-row').length > 1) {
            row.remove();
        } else {
            // The last row is never removed, it is only cleared
            row.querySelector('.item-product').value = '';
            row.querySelector('.item-qty').value = 1;
        }
        reindex();
        updateTotals();
    });

    rows.addEventListener('input', updateTotals);
    rows.addEventListener('change', updateTotals);
    discountInput.addEventListener('input', updateTotals);
    form.addEventListener('submit', reindex);

    updateTotals();
});