document.addEventListener('DOMContentLoaded', function () {

    // Chart.js is loaded from a CDN. Without internet the charts are simply not drawn.
    if (typeof Chart === 'undefined') {
        return;
    }

    var palette = ['#0d6efd', '#198754', '#ffc107', '#dc3545', '#0dcaf0',
                   '#6f42c1', '#fd7e14', '#20c997', '#6c757d', '#d63384'];

    // The page puts the numbers into data- attributes of the canvas tags, separated by |
    function readList(canvas, attribute) {
        var text = canvas.getAttribute(attribute);
        return text ? text.split('|') : [];
    }

    document.querySelectorAll('canvas.report-chart').forEach(function (canvas) {
        var labels = readList(canvas, 'data-labels');
        var values = readList(canvas, 'data-values').map(Number);

        // data-limit="10" shows only the first 10 entries
        var limit = parseInt(canvas.getAttribute('data-limit'), 10);
        if (limit > 0) {
            labels = labels.slice(0, limit);
            values = values.slice(0, limit);
        }

        var type = canvas.getAttribute('data-type') || 'bar';
        var horizontal = canvas.getAttribute('data-horizontal') === 'true';
        var title = canvas.getAttribute('data-title') || '';
        var isDoughnut = (type === 'doughnut');

        new Chart(canvas, {
            type: type,
            data: {
                labels: labels,
                datasets: [{
                    label: title,
                    data: values,
                    backgroundColor: isDoughnut
                        ? labels.map(function (label, index) { return palette[index % palette.length]; })
                        : 'rgba(13, 110, 253, 0.75)',
                    borderRadius: isDoughnut ? 0 : 4
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                indexAxis: horizontal ? 'y' : 'x',
                plugins: { legend: { display: isDoughnut, position: 'bottom' } },
                scales: isDoughnut ? {} : { x: { beginAtZero: true }, y: { beginAtZero: true } }
            }
        });
    });
});