document.addEventListener('DOMContentLoaded', function () {

    // Chart.js is loaded from a CDN. Without internet the charts are simply not drawn.
    if (typeof Chart === 'undefined') {
        return;
    }

    // The page puts the numbers into data- attributes of the canvas tags.
    function readList(canvas, attribute, asNumbers) {
        var text = canvas.getAttribute(attribute);
        if (!text) {
            return [];
        }
        var parts = text.split(',');
        return asNumbers ? parts.map(Number) : parts;
    }

    // Chart 1: sales per day
    var salesCanvas = document.getElementById('salesChart');
    if (salesCanvas) {
        new Chart(salesCanvas, {
            type: 'bar',
            data: {
                labels: readList(salesCanvas, 'data-labels', false),
                datasets: [{
                    label: 'Sales (Rs)',
                    data: readList(salesCanvas, 'data-values', true),
                    backgroundColor: 'rgba(13, 110, 253, 0.75)',
                    borderRadius: 4
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: { legend: { display: false } },
                scales: { y: { beginAtZero: true } }
            }
        });
    }

    // Chart 2: orders per status
    var statusCanvas = document.getElementById('statusChart');
    if (statusCanvas) {
        var colours = {
            PENDING: '#ffc107',
            CONFIRMED: '#0dcaf0',
            SHIPPED: '#0d6efd',
            DELIVERED: '#198754',
            CANCELLED: '#dc3545'
        };
        var statusLabels = readList(statusCanvas, 'data-labels', false);
        new Chart(statusCanvas, {
            type: 'doughnut',
            data: {
                labels: statusLabels,
                datasets: [{
                    data: readList(statusCanvas, 'data-values', true),
                    backgroundColor: statusLabels.map(function (label) {
                        return colours[label] || '#6c757d';
                    })
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: { legend: { position: 'bottom' } }
            }
        });
    }
});