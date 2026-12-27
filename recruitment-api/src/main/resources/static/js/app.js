(function () {
  'use strict';

  var state = {
    dt: '',
    dates: [],
    charts: {},
    keyword: '',
    province: '',
    selectedProvince: '',
    mapMetric: 'jobCount',
    provinceData: [],
    allProvinces: [],
    mapRegistered: false
  };

  // 通过 API 访问时用相对路径；直接双击打开 index.html 时默认请求本机 8080 端口
  var API_BASE = window.API_BASE || (window.location.protocol === 'file:' ? 'http://localhost:8080' : '');

  var COLORS = ['#22d3ee', '#3b82f6', '#a78bfa', '#f59e0b', '#34d399', '#fb7185', '#facc15', '#38bdf8'];
  var TEXT_COLOR = '#9fc4e6';
  var GRID_LINE = 'rgba(72, 150, 220, 0.16)';
  var AXIS_LINE = 'rgba(72, 150, 220, 0.28)';
  var ALL_PROVINCES = ['北京', '天津', '河北', '山西', '内蒙古', '辽宁', '吉林', '黑龙江', '上海', '江苏',
    '浙江', '安徽', '福建', '江西', '山东', '河南', '湖北', '湖南', '广东', '广西', '海南', '重庆',
    '四川', '贵州', '云南', '西藏', '陕西', '甘肃', '青海', '宁夏', '新疆', '台湾', '香港', '澳门'];

  function $(id) {
    return document.getElementById(id);
  }

  function esc(value) {
    return String(value === null || value === undefined ? '' : value).replace(/[&<>"']/g, function (ch) {
      return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[ch];
    });
  }

  function fmtSalary(value) {
    if (value === null || value === undefined || value === '') {
      return '—';
    }
    return Number(value).toFixed(1) + 'K';
  }

  function fmtInt(value) {
    if (value === null || value === undefined || value === '') {
      return '—';
    }
    return Number(value).toLocaleString('zh-CN');
  }

  function withParams(path, params) {
    var parts = [];
    Object.keys(params).forEach(function (key) {
      if (params[key] !== undefined && params[key] !== null && params[key] !== '') {
        parts.push(encodeURIComponent(key) + '=' + encodeURIComponent(params[key]));
      }
    });
    return parts.length ? path + '?' + parts.join('&') : path;
  }

  function api(path, options) {
    return fetch(API_BASE + path, options).then(function (response) {
      return response.json().catch(function () {
        return null;
      }).then(function (body) {
        if (!response.ok || !body || body.code !== 0) {
          var message = body && body.message ? body.message : '请求失败 (' + response.status + ')';
          throw new Error(message);
        }
        return body.data;
      });
    });
  }

  function showError(message) {
    var el = $('globalError');
    el.textContent = message;
    el.classList.remove('hidden');
  }

  function hideError() {
    $('globalError').classList.add('hidden');
  }

  function tooltip(extra) {
    var base = {
      backgroundColor: 'rgba(4, 20, 42, 0.94)',
      borderColor: 'rgba(57, 213, 255, 0.55)',
      borderWidth: 1,
      textStyle: { color: '#d8ecff', fontSize: 12 },
      extraCssText: 'box-shadow: 0 0 18px rgba(0, 170, 255, 0.35); border-radius: 6px;'
    };
    Object.keys(extra || {}).forEach(function (key) {
      base[key] = extra[key];
    });
    return base;
  }

  function linearGradient(c1, c2, horizontal) {
    if (!window.echarts || !window.echarts.graphic) {
      return c2;
    }
    return new window.echarts.graphic.LinearGradient(
      horizontal ? 0 : 0,
      horizontal ? 0 : 0,
      horizontal ? 1 : 0,
      horizontal ? 0 : 1,
      [{ offset: 0, color: c1 }, { offset: 1, color: c2 }]
    );
  }

  function initChart(id) {
    if (!window.echarts) {
      return null;
    }
    if (state.charts[id]) {
      return state.charts[id];
    }
    var el = $(id);
    if (!el) {
      return null;
    }
    var chart = window.echarts.init(el);
    state.charts[id] = chart;
    return chart;
  }

  function emptyOption(text) {
    return {
      title: {
        text: text || '暂无数据',
        left: 'center',
        top: 'middle',
        textStyle: { color: '#6f93b5', fontSize: 13, fontWeight: 'normal' }
      }
    };
  }

  function normalizeGeoProvinceName(name) {
    if (!name) {
      return '';
    }
    return name.replace(/(特别行政区|壮族自治区|回族自治区|维吾尔自治区|自治区|省|市)$/g, '');
  }

  function registerChinaMap() {
    if (!window.echarts || !window.CHINA_GEOJSON) {
      return false;
    }
    if (state.mapRegistered) {
      return true;
    }
    var features = (window.CHINA_GEOJSON.features || []).filter(function (feature) {
      return feature.properties && feature.properties.name;
    }).map(function (feature) {
      var props = {};
      var origin = feature.properties || {};
      Object.keys(origin).forEach(function (key) {
        props[key] = origin[key];
      });
      props.fullName = origin.name;
      props.name = normalizeGeoProvinceName(origin.name);
      return { type: feature.type, geometry: feature.geometry, properties: props };
    });
    window.echarts.registerMap('china', { type: 'FeatureCollection', features: features });
    state.mapRegistered = true;
    return true;
  }

  function filterParams(extra) {
    var params = { dt: state.dt, keyword: state.keyword, province: state.province };
    Object.keys(extra || {}).forEach(function (key) {
      params[key] = extra[key];
    });
    return params;
  }

  /* ====================== render ====================== */

  function renderOverview(overview, provinceList) {
    if (!overview) {
      $('kpiJobs').textContent = '—';
      $('kpiAvgSalary').textContent = '—';
      $('kpiCities').textContent = '—';
      $('kpiCompanies').textContent = '—';
      $('kpiHotProvince').textContent = '—';
      $('kpiJobsFoot').textContent = '有效薪资岗位 —';
      $('kpiAvgSalaryFoot').textContent = '单岗位最高均薪 —';
      $('kpiHotProvinceFoot').textContent = '覆盖省份 — 个';
      return;
    }
    $('kpiJobs').textContent = fmtInt(overview.totalJobs);
    $('kpiJobsFoot').textContent = '有效薪资岗位 ' + fmtInt(overview.validSalaryJobs);
    $('kpiAvgSalary').textContent = fmtSalary(overview.avgSalary);
    $('kpiAvgSalaryFoot').textContent = '单岗位最高均薪 ' + fmtSalary(overview.maxSalary);
    $('kpiCities').textContent = fmtInt(overview.cityCount);
    $('kpiCompanies').textContent = fmtInt(overview.companyCount);

    var list = provinceList || [];
    var hot = null;
    list.forEach(function (item) {
      if (!hot || (item.jobCount || 0) > (hot.jobCount || 0)) {
        hot = item;
      }
    });
    $('kpiHotProvince').textContent = hot ? hot.province : '—';
    $('kpiHotProvinceFoot').textContent = hot
      ? '覆盖 ' + list.length + ' 个省份 · 均薪 ' + fmtSalary(hot.avgSalary)
      : '覆盖省份 — 个';
  }

  function renderProvinceRank(list) {
    var chart = initChart('chartProvinceRank');
    if (!chart) {
      return;
    }
    if (!list || !list.length) {
      chart.setOption(emptyOption(), true);
      return;
    }
    var top = list.slice(0, 10).reverse();
    var option = {
      tooltip: tooltip({
        trigger: 'axis',
        axisPointer: { type: 'shadow' },
        formatter: function (params) {
          var item = top[params[0].dataIndex];
          return '<b style="color:#5fe0ff">' + esc(item.province) + '</b>'
            + '<br/>岗位数：' + fmtInt(item.jobCount)
            + '<br/>平均月薪：' + fmtSalary(item.avgSalary)
            + '<br/>覆盖城市：' + fmtInt(item.cityCount) + ' 个';
        }
      }),
      grid: { left: 58, right: 40, top: 4, bottom: 12 },
      xAxis: {
        type: 'value',
        axisLabel: { color: TEXT_COLOR, fontSize: 10 },
        splitLine: { lineStyle: { color: GRID_LINE } }
      },
      yAxis: {
        type: 'category',
        data: top.map(function (item) { return item.province; }),
        axisLabel: { color: TEXT_COLOR, fontSize: 10, width: 50, overflow: 'truncate' },
        axisLine: { lineStyle: { color: AXIS_LINE } },
        axisTick: { show: false }
      },
      series: [
        {
          name: '岗位数',
          type: 'bar',
          barMaxWidth: 12,
          data: top.map(function (item) { return item.jobCount; }),
          itemStyle: { borderRadius: [0, 4, 4, 0], color: linearGradient('#1d4ed8', '#22d3ee', true) },
          label: { show: true, position: 'right', color: '#bfe8ff', fontSize: 10 }
        }
      ]
    };
    chart.setOption(option, true);
    chart.off('click');
    chart.on('click', function (params) {
      if (params.name) {
        selectProvince(params.name);
      }
    });
  }

  function renderCity(list) {
    var chart = initChart('chartCity');
    if (!chart) {
      return;
    }
    if (!list || !list.length) {
      chart.setOption(emptyOption(), true);
      return;
    }
    var option = {
      tooltip: tooltip({
        trigger: 'axis',
        axisPointer: { type: 'shadow' },
        formatter: function (params) {
          var item = list[params[0].dataIndex];
          return '<b style="color:#5fe0ff">' + esc(item.city) + '</b>'
            + '<br/>岗位数：' + fmtInt(item.jobCount)
            + '<br/>平均月薪：' + fmtSalary(item.avgSalary)
            + '<br/>平均区间：' + fmtSalary(item.avgMinSalary) + ' - ' + fmtSalary(item.avgMaxSalary);
        }
      }),
      legend: {
        data: ['岗位数', '平均月薪'],
        top: 0,
        right: 0,
        itemWidth: 10,
        itemHeight: 8,
        textStyle: { color: TEXT_COLOR, fontSize: 10 }
      },
      grid: { left: 40, right: 44, top: 26, bottom: 40 },
      xAxis: {
        type: 'category',
        data: list.map(function (item) { return item.city; }),
        axisLabel: { color: TEXT_COLOR, fontSize: 10, rotate: 28, interval: 0 },
        axisLine: { lineStyle: { color: AXIS_LINE } },
        axisTick: { show: false }
      },
      yAxis: [
        {
          type: 'value',
          axisLabel: { color: TEXT_COLOR, fontSize: 10 },
          splitLine: { lineStyle: { color: GRID_LINE } }
        },
        {
          type: 'value',
          axisLabel: { color: TEXT_COLOR, fontSize: 10, formatter: '{value}K' },
          splitLine: { show: false }
        }
      ],
      series: [
        {
          name: '岗位数',
          type: 'bar',
          barMaxWidth: 16,
          data: list.map(function (item) { return item.jobCount; }),
          itemStyle: { borderRadius: [3, 3, 0, 0], color: linearGradient('#22d3ee', '#1d4ed8', false) }
        },
        {
          name: '平均月薪',
          type: 'line',
          yAxisIndex: 1,
          smooth: true,
          symbolSize: 5,
          data: list.map(function (item) { return item.avgSalary; }),
          lineStyle: { width: 2, color: '#ffd166' },
          itemStyle: { color: '#ffd166' }
        }
      ]
    };
    chart.setOption(option, true);
  }

  function renderEducation(list) {
    var chart = initChart('chartEducation');
    if (!chart) {
      return;
    }
    if (!list || !list.length) {
      chart.setOption(emptyOption(), true);
      return;
    }
    var data = list.map(function (item) {
      return {
        name: item.education,
        value: item.jobCount,
        ratio: item.ratio,
        avgSalary: item.avgSalary
      };
    });
    var option = {
      color: COLORS,
      tooltip: tooltip({
        trigger: 'item',
        formatter: function (params) {
          return '<b>' + esc(params.name) + '</b>'
            + '<br/>岗位数：' + fmtInt(params.value)
            + '<br/>占比：' + (params.data.ratio === null || params.data.ratio === undefined ? '—' : Number(params.data.ratio).toFixed(1) + '%')
            + '<br/>平均月薪：' + fmtSalary(params.data.avgSalary);
        }
      }),
      legend: {
        type: 'scroll',
        bottom: 0,
        textStyle: { color: TEXT_COLOR, fontSize: 10 },
        itemWidth: 8,
        itemHeight: 8,
        pageTextStyle: { color: TEXT_COLOR },
        pageIconColor: '#39d5ff',
        pageIconInactiveColor: '#3c5d7d'
      },
      series: [
        {
          name: '学历分布',
          type: 'pie',
          radius: ['40%', '65%'],
          center: ['50%', '43%'],
          avoidLabelOverlap: true,
          itemStyle: { borderColor: '#05142b', borderWidth: 2 },
          label: {
            color: TEXT_COLOR,
            fontSize: 10,
            formatter: function (params) {
              return params.name + '\n' + Number(params.percent).toFixed(0) + '%';
            }
          },
          labelLine: { length: 5, length2: 4, lineStyle: { color: 'rgba(120,170,220,0.4)' } },
          data: data
        }
      ]
    };
    chart.setOption(option, true);
  }

  function renderExperience(list) {
    var chart = initChart('chartExperience');
    if (!chart) {
      return;
    }
    if (!list || !list.length) {
      chart.setOption(emptyOption(), true);
      return;
    }
    var option = {
      tooltip: tooltip({
        trigger: 'axis',
        axisPointer: { type: 'shadow' },
        formatter: function (params) {
          var item = list[params[0].dataIndex];
          return '<b>' + esc(item.experience) + '</b>'
            + '<br/>平均月薪：' + fmtSalary(item.avgSalary)
            + '<br/>岗位数：' + fmtInt(item.jobCount);
        }
      }),
      grid: { left: 38, right: 10, top: 22, bottom: 28 },
      xAxis: {
        type: 'category',
        data: list.map(function (item) { return item.experience; }),
        axisLabel: { color: TEXT_COLOR, fontSize: 10, interval: 0, rotate: list.length > 4 ? 22 : 0 },
        axisLine: { lineStyle: { color: AXIS_LINE } },
        axisTick: { show: false }
      },
      yAxis: {
        type: 'value',
        axisLabel: { color: TEXT_COLOR, fontSize: 10, formatter: '{value}K' },
        splitLine: { lineStyle: { color: GRID_LINE } }
      },
      series: [
        {
          name: '平均月薪',
          type: 'bar',
          barMaxWidth: 22,
          data: list.map(function (item) { return item.avgSalary; }),
          itemStyle: { borderRadius: [3, 3, 0, 0], color: linearGradient('#22d3ee', '#1d4ed8', false) },
          label: {
            show: true,
            position: 'top',
            color: '#bfe8ff',
            fontSize: 9,
            formatter: function (params) {
              return params.value === null || params.value === undefined ? '' : Number(params.value).toFixed(1) + 'K';
            }
          }
        }
      ]
    };
    chart.setOption(option, true);
  }

  function renderSkill(list) {
    var chart = initChart('chartSkill');
    if (!chart) {
      return;
    }
    if (!list || !list.length) {
      chart.setOption(emptyOption(), true);
      return;
    }
    var top = list.slice(0, 10).reverse();
    var option = {
      tooltip: tooltip({
        trigger: 'axis',
        axisPointer: { type: 'shadow' },
        formatter: function (params) {
          var item = top[params[0].dataIndex];
          return '<b>' + esc(item.skill) + '</b><br/>出现岗位数：' + fmtInt(item.jobCount);
        }
      }),
      grid: { left: 72, right: 34, top: 4, bottom: 12 },
      xAxis: {
        type: 'value',
        axisLabel: { color: TEXT_COLOR, fontSize: 10 },
        splitLine: { lineStyle: { color: GRID_LINE } }
      },
      yAxis: {
        type: 'category',
        data: top.map(function (item) { return item.skill; }),
        axisLabel: { color: TEXT_COLOR, fontSize: 10, width: 64, overflow: 'truncate' },
        axisLine: { lineStyle: { color: AXIS_LINE } },
        axisTick: { show: false }
      },
      series: [
        {
          name: '岗位数',
          type: 'bar',
          barMaxWidth: 11,
          data: top.map(function (item) { return item.jobCount; }),
          itemStyle: { borderRadius: [0, 4, 4, 0], color: linearGradient('#3b82f6', '#22d3ee', true) },
          label: { show: true, position: 'right', color: '#bfe8ff', fontSize: 10 }
        }
      ]
    };
    chart.setOption(option, true);
  }

  function renderIndustry(list) {
    var chart = initChart('chartIndustry');
    if (!chart) {
      return;
    }
    if (!list || !list.length) {
      chart.setOption(emptyOption(), true);
      return;
    }
    var top = list.slice(0, 8).reverse();
    var option = {
      tooltip: tooltip({
        trigger: 'axis',
        axisPointer: { type: 'shadow' },
        formatter: function (params) {
          var item = top[params[0].dataIndex];
          return '<b>' + esc(item.industry) + '</b>'
            + '<br/>岗位数：' + fmtInt(item.jobCount)
            + '<br/>平均月薪：' + fmtSalary(item.avgSalary);
        }
      }),
      grid: { left: 82, right: 36, top: 4, bottom: 12 },
      xAxis: {
        type: 'value',
        axisLabel: { color: TEXT_COLOR, fontSize: 10 },
        splitLine: { lineStyle: { color: GRID_LINE } }
      },
      yAxis: {
        type: 'category',
        data: top.map(function (item) { return item.industry; }),
        axisLabel: { color: TEXT_COLOR, fontSize: 10, width: 74, overflow: 'truncate' },
        axisLine: { lineStyle: { color: AXIS_LINE } },
        axisTick: { show: false }
      },
      series: [
        {
          name: '岗位数',
          type: 'bar',
          barMaxWidth: 12,
          data: top.map(function (item) { return item.jobCount; }),
          itemStyle: { borderRadius: [0, 4, 4, 0], color: linearGradient('#0ea5e9', '#34d399', true) },
          label: { show: true, position: 'right', color: '#bfe8ff', fontSize: 10 }
        }
      ]
    };
    chart.setOption(option, true);
  }

  function renderSalaryDist(list) {
    var chart = initChart('chartSalary');
    if (!chart) {
      return;
    }
    if (!list || !list.length) {
      chart.setOption(emptyOption(), true);
      return;
    }
    var option = {
      tooltip: tooltip({
        trigger: 'axis',
        axisPointer: { type: 'shadow' },
        formatter: function (params) {
          var item = list[params[0].dataIndex];
          return '<b>' + esc(item.bucket) + '</b><br/>岗位数：' + fmtInt(item.jobCount);
        }
      }),
      grid: { left: 34, right: 10, top: 22, bottom: 32 },
      xAxis: {
        type: 'category',
        data: list.map(function (item) { return item.bucket; }),
        axisLabel: { color: TEXT_COLOR, fontSize: 10, interval: 0, rotate: 22 },
        axisLine: { lineStyle: { color: AXIS_LINE } },
        axisTick: { show: false }
      },
      yAxis: {
        type: 'value',
        axisLabel: { color: TEXT_COLOR, fontSize: 10 },
        splitLine: { lineStyle: { color: GRID_LINE } }
      },
      series: [
        {
          name: '岗位数',
          type: 'bar',
          barMaxWidth: 24,
          data: list.map(function (item) { return item.jobCount; }),
          itemStyle: { borderRadius: [3, 3, 0, 0], color: linearGradient('#ffd166', '#f59e0b', false) },
          label: { show: true, position: 'top', color: '#ffe6a6', fontSize: 9 }
        }
      ]
    };
    chart.setOption(option, true);
  }

  function renderMap(list) {
    var chart = initChart('chartMap');
    if (!chart) {
      return;
    }
    if (!registerChinaMap()) {
      chart.setOption(emptyOption('中国地图资源未加载'), true);
      return;
    }
    var data = list || [];
    state.provinceData = data;
    var byProvince = {};
    data.forEach(function (item) {
      if (item.province) {
        byProvince[item.province] = item;
      }
    });
    var metric = state.mapMetric;
    var isSalary = metric === 'avgSalary';
    var values = data.map(function (item) {
      if (isSalary) {
        return item.avgSalary === null || item.avgSalary === undefined ? 0 : Number(item.avgSalary);
      }
      return Number(item.jobCount || 0);
    });
    var maxVal = Math.max.apply(null, values.concat([isSalary ? 10 : 1]));
    var mapData = ALL_PROVINCES.map(function (name) {
      var item = byProvince[name];
      var value = 0;
      if (item) {
        value = isSalary
          ? (item.avgSalary === null || item.avgSalary === undefined ? 0 : Number(item.avgSalary))
          : Number(item.jobCount || 0);
      }
      var dataItem = { name: name, value: value };
      if (name === '河北') {
        // 河北环抱北京、天津，默认标签紧贴北京，向左下挪一点到河北腹地
        dataItem.label = {
          show: true,
          offset: [-18, 12],
          color: 'rgba(190, 225, 255, 0.72)',
          fontSize: 9
        };
      }
      return dataItem;
    });

    var option = {
      tooltip: tooltip({
        trigger: 'item',
        formatter: function (params) {
          var name = params.name;
          var item = byProvince[name];
          if (!item) {
            return '<b>' + esc(name) + '</b><br/>暂无匹配岗位';
          }
          return '<b style="color:#5fe0ff">' + esc(name) + '</b>'
            + '<br/>岗位数：' + fmtInt(item.jobCount)
            + '<br/>平均月薪：' + fmtSalary(item.avgSalary)
            + '<br/>薪资区间：' + fmtSalary(item.avgMinSalary) + ' - ' + fmtSalary(item.avgMaxSalary)
            + '<br/>覆盖城市：' + fmtInt(item.cityCount) + ' 个'
            + '<br/><span style="color:#7ea6c9">点击查看该省岗位</span>';
        }
      }),
      visualMap: {
        min: 0,
        max: maxVal,
        left: 14,
        bottom: 12,
        itemWidth: 10,
        itemHeight: 88,
        text: ['高', '低'],
        textStyle: { color: TEXT_COLOR, fontSize: 10 },
        calculable: false,
        seriesIndex: 0,
        inRange: {
          color: isSalary
            ? ['#08254a', '#0e5a8a', '#16a3c9', '#ffd166', '#ff8a3d']
            : ['#08254a', '#0d4d86', '#0f86c4', '#22d3ee', '#ffd166']
        }
      },
      series: [
        {
          name: isSalary ? '平均月薪' : '岗位数',
          type: 'map',
          map: 'china',
          roam: true,
          layoutCenter: ['50%', '50%'],
          layoutSize: '96%',
          scaleLimit: { min: 0.8, max: 4 },
          selectedMode: 'single',
          label: { show: true, color: 'rgba(190, 225, 255, 0.72)', fontSize: 9 },
          itemStyle: {
            areaColor: '#071e3d',
            borderColor: 'rgba(64, 190, 255, 0.65)',
            borderWidth: 0.7,
            shadowColor: 'rgba(0, 150, 255, 0.35)',
            shadowBlur: 10
          },
          emphasis: {
            label: { color: '#ffffff', fontSize: 11 },
            itemStyle: {
              areaColor: '#ffb020',
              borderColor: '#ffffff',
              borderWidth: 1.2,
              shadowColor: 'rgba(255, 180, 40, 0.7)',
              shadowBlur: 16
            }
          },
          select: {
            label: { color: '#ffffff' },
            itemStyle: { areaColor: '#1e90ff', borderColor: '#ffffff', borderWidth: 1.2 }
          },
          data: mapData
        }
      ]
    };
    chart.setOption(option, true);
    if (state.selectedProvince) {
      chart.dispatchAction({ type: 'select', name: state.selectedProvince });
    }
    if (!chart.__provinceClickBound) {
      chart.on('click', function (params) {
        if (params.componentType === 'series' && params.name) {
          selectProvince(params.name);
        }
      });
      chart.__provinceClickBound = true;
    }
  }

  function renderJobs(list, scopeLabel) {
    var container = $('jobList');
    var jobs = list || [];
    var title = '岗位明细';
    if (scopeLabel) {
      title = scopeLabel + ' · 岗位明细';
    } else if (state.keyword) {
      title = '“' + state.keyword + '” 匹配岗位';
    } else if (state.province) {
      title = state.province + ' · 岗位明细';
    }
    $('jobsTitle').textContent = title;
    $('jobsCount').textContent = jobs.length ? '展示 ' + jobs.length + ' 个岗位' : '暂无匹配岗位';
    if (!jobs.length) {
      container.innerHTML = '<div class="job-empty">暂无匹配岗位，试试调整关键词或省份</div>';
      return;
    }
    container.innerHTML = jobs.map(function (job) {
      var salary = job.salaryAvg !== null && job.salaryAvg !== undefined
        ? fmtSalary(job.salaryAvg)
        : (job.salaryRaw || '面议');
      var skills = (job.skills || '').split(/[,，;；/|]/).map(function (s) {
        return s.trim();
      }).filter(function (s) {
        return s.length > 0;
      }).slice(0, 4);
      var location = [job.province, job.city].filter(function (s) { return s; }).join(' · ');
      return '<article class="job-card">'
        + '<div class="job-main">'
        + '<h3 class="job-title" title="' + esc(job.title) + '">' + esc(job.title) + '</h3>'
        + '<span class="job-salary">' + esc(salary) + '</span>'
        + '</div>'
        + '<div class="job-company" title="' + esc(job.company) + '">' + esc(job.company || '—') + '</div>'
        + '<div class="job-tags">'
        + '<span class="tag tag-loc">' + esc(location || '—') + '</span>'
        + '<span class="tag">' + esc(job.education || '不限') + '</span>'
        + '<span class="tag">' + esc(job.experience || '不限') + '</span>'
        + '<span class="tag">' + esc(job.industry || '其他') + '</span>'
        + '</div>'
        + (skills.length
          ? '<div class="job-skills">' + skills.map(function (skill) {
            return '<span class="skill-chip">' + esc(skill) + '</span>';
          }).join('') + '</div>'
          : '')
        + '</article>';
    }).join('');
  }

  function updateMapHint() {
    var parts = [];
    if (state.keyword) {
      parts.push('关键词“' + state.keyword + '”');
    }
    if (state.province) {
      parts.push('省份：' + state.province);
    }
    if (state.selectedProvince) {
      parts.push('已选省份：' + state.selectedProvince);
    }
    $('mapHint').textContent = parts.length
      ? parts.join(' · ') + ' · 点击地图省份可切换'
      : '点击省份查看该省岗位，滚轮缩放地图';
  }

  function clearDashboard() {
    renderOverview(null, null);
    ['chartProvinceRank', 'chartCity', 'chartEducation', 'chartExperience', 'chartSkill', 'chartIndustry', 'chartSalary'].forEach(function (id) {
      var chart = initChart(id);
      if (chart) {
        chart.setOption(emptyOption(), true);
      }
    });
    renderMap([]);
    renderJobs(null, '');
    updateMapHint();
  }

  /* ====================== data loading ====================== */

  function loadDates() {
    return api('/api/meta/dates').then(function (dates) {
      state.dates = dates || [];
      var select = $('dateSelect');
      select.innerHTML = '';
      if (!state.dates.length) {
        var empty = document.createElement('option');
        empty.value = '';
        empty.textContent = '暂无数据';
        select.appendChild(empty);
        state.dt = '';
        return;
      }
      state.dates.forEach(function (dt) {
        var option = document.createElement('option');
        option.value = dt;
        option.textContent = dt;
        select.appendChild(option);
      });
      state.dt = state.dates[0];
      select.value = state.dt;
    });
  }

  function renderProvinceSelect() {
    var select = $('provinceSelect');
    var current = state.province;
    select.innerHTML = '<option value="">全部省份</option>';
    var names = state.allProvinces.length ? state.allProvinces : ALL_PROVINCES;
    names.forEach(function (name) {
      var option = document.createElement('option');
      option.value = name;
      option.textContent = name;
      select.appendChild(option);
    });
    select.value = current;
  }

  function loadProvinceOptions() {
    return api(withParams('/api/province-dist', { dt: state.dt })).then(function (list) {
      state.allProvinces = (list || []).map(function (item) {
        return item.province;
      }).filter(function (name) {
        return !!name;
      });
      renderProvinceSelect();
    }).catch(function () {
      renderProvinceSelect();
    });
  }

  function loadDashboard() {
    hideError();
    var refreshBtn = $('refreshBtn');
    refreshBtn.disabled = true;
    refreshBtn.textContent = '加载中…';
    if (!window.echarts) {
      showError('ECharts 脚本未加载，请检查 js/echarts.min.js 是否存在。');
    }
    registerChinaMap();
    updateMapHint();

    var base = filterParams();
    var provincePromise = api(withParams('/api/province-dist', base)).catch(function () {
      return null;
    });
    var jobsPromise = api(withParams('/api/jobs', filterParams({ limit: 12 }))).catch(function () {
      return null;
    });

    return Promise.all([
      api(withParams('/api/overview', base)),
      api(withParams('/api/city-salary', filterParams({ limit: 10 }))),
      api(withParams('/api/education-dist', base)),
      api(withParams('/api/experience-salary', base)),
      api(withParams('/api/industry-dist', filterParams({ limit: 8 }))),
      api(withParams('/api/skill-freq', filterParams({ limit: 10 }))),
      api(withParams('/api/salary-dist', base)),
      provincePromise,
      jobsPromise
    ]).then(function (results) {
      var provinces = results[7];
      renderOverview(results[0], provinces);
      renderProvinceRank(provinces);
      renderMap(provinces);
      renderCity(results[1]);
      renderEducation(results[2]);
      renderExperience(results[3]);
      renderIndustry(results[4]);
      renderSkill(results[5]);
      renderSalaryDist(results[6]);
      if (provinces === null) {
        showError('省级分布接口异常：请重新运行 ETL 流水线生成 ads_province_salary / ads_job_detail 表');
      }
      renderJobs(results[8], '');
    }).catch(function (error) {
      showError('数据加载失败：' + error.message + '（请确认 API 已连接 MySQL 且已运行最新 ETL 流水线）');
      clearDashboard();
    }).finally(function () {
      refreshBtn.disabled = false;
      refreshBtn.textContent = '刷新数据';
    });
  }

  function loadJobsForCurrentFilter() {
    api(withParams('/api/jobs', filterParams({ limit: 12 }))).then(function (list) {
      renderJobs(list, '');
    }).catch(function () {
      renderJobs(null, '');
    });
  }

  function loadProvinceJobs(province) {
    api(withParams('/api/jobs', filterParams({ province: province, limit: 12 }))).then(function (list) {
      renderJobs(list, province);
    }).catch(function () {
      renderJobs(null, province);
    });
  }

  function selectProvince(name) {
    var chart = state.charts.chartMap;
    if (state.selectedProvince === name) {
      state.selectedProvince = '';
      if (chart) {
        chart.dispatchAction({ type: 'unselect', name: name });
      }
      updateMapHint();
      loadJobsForCurrentFilter();
      return;
    }
    state.selectedProvince = name;
    if (chart) {
      chart.dispatchAction({ type: 'select', name: name });
    }
    updateMapHint();
    loadProvinceJobs(name);
  }

  /* ====================== QA ====================== */

  function askQuestion() {
    var input = $('qaInput');
    var question = input.value.trim();
    if (!question) {
      input.focus();
      return;
    }
    var button = $('qaSubmit');
    button.disabled = true;
    button.textContent = '分析中…';
    var answerBox = $('qaAnswer');
    answerBox.classList.remove('hidden');
    $('qaSource').textContent = '';
    $('qaSource').className = 'source-badge';
    $('qaMetric').textContent = '';
    $('qaAnswerText').textContent = '正在查询指标并生成解读…';

    api('/api/qa/ask', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ question: question, dt: state.dt || null })
    }).then(function (data) {
      var sourceEl = $('qaSource');
      if (data.source === 'deepseek') {
        sourceEl.textContent = 'DeepSeek 解读';
        sourceEl.className = 'source-badge is-ai';
      } else {
        sourceEl.textContent = '本地规则解读';
        sourceEl.className = 'source-badge is-rule';
      }
      $('qaMetric').textContent = data.metric && data.metric !== 'none' ? '指标：' + data.metric : '';
      $('qaAnswerText').textContent = data.answer || '暂无回答';
    }).catch(function (error) {
      $('qaAnswerText').textContent = '提问失败：' + error.message;
    }).finally(function () {
      button.disabled = false;
      button.textContent = '提问';
    });
  }

  function openQaModal() {
    $('qaModal').classList.remove('hidden');
    setTimeout(function () { $('qaInput').focus(); }, 50);
  }

  function closeQaModal() {
    $('qaModal').classList.add('hidden');
  }

  /* ====================== clock / events ====================== */

  function updateClock() {
    var now = new Date();
    var pad = function (n) { return n < 10 ? '0' + n : '' + n; };
    $('clockTime').textContent = pad(now.getHours()) + ':' + pad(now.getMinutes()) + ':' + pad(now.getSeconds());
    var weeks = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'];
    $('clockDate').textContent = now.getFullYear() + '-' + pad(now.getMonth() + 1) + '-' + pad(now.getDate()) + ' ' + weeks[now.getDay()];
  }

  function applySearch() {
    state.keyword = $('keywordInput').value.trim();
    state.province = $('provinceSelect').value;
    state.selectedProvince = '';
    loadDashboard();
  }

  function bindEvents() {
    $('dateSelect').addEventListener('change', function (event) {
      state.dt = event.target.value;
      state.selectedProvince = '';
      loadProvinceOptions().then(loadDashboard);
    });
    $('refreshBtn').addEventListener('click', function () {
      loadProvinceOptions().then(loadDashboard);
    });
    $('searchForm').addEventListener('submit', function (event) {
      event.preventDefault();
      applySearch();
    });
    $('resetBtn').addEventListener('click', function () {
      $('keywordInput').value = '';
      $('provinceSelect').value = '';
      state.keyword = '';
      state.province = '';
      state.selectedProvince = '';
      loadDashboard();
    });
    $('provinceSelect').addEventListener('change', function (event) {
      state.province = event.target.value;
      state.selectedProvince = '';
      loadDashboard();
    });
    Array.prototype.forEach.call(document.querySelectorAll('.quick-tag'), function (tag) {
      tag.addEventListener('click', function () {
        $('keywordInput').value = tag.getAttribute('data-keyword') || '';
        applySearch();
      });
    });
    Array.prototype.forEach.call(document.querySelectorAll('.metric-btn'), function (btn) {
      btn.addEventListener('click', function () {
        state.mapMetric = btn.getAttribute('data-metric') || 'jobCount';
        Array.prototype.forEach.call(document.querySelectorAll('.metric-btn'), function (item) {
          item.classList.toggle('active', item === btn);
        });
        renderMap(state.provinceData);
      });
    });
    $('qaOpenBtn').addEventListener('click', openQaModal);
    $('qaCloseBtn').addEventListener('click', closeQaModal);
    $('qaModal').addEventListener('click', function (event) {
      if (event.target === $('qaModal')) {
        closeQaModal();
      }
    });
    $('qaForm').addEventListener('submit', function (event) {
      event.preventDefault();
      askQuestion();
    });
    Array.prototype.forEach.call(document.querySelectorAll('.chip'), function (chip) {
      chip.addEventListener('click', function () {
        $('qaInput').value = chip.textContent;
        askQuestion();
      });
    });
    window.addEventListener('resize', function () {
      Object.keys(state.charts).forEach(function (key) {
        state.charts[key].resize();
      });
    });
  }

  document.addEventListener('DOMContentLoaded', function () {
    bindEvents();
    updateClock();
    setInterval(updateClock, 1000);
    registerChinaMap();
    loadDates().then(function () {
      return loadProvinceOptions();
    }).then(function () {
      return loadDashboard();
    }).catch(function (error) {
      showError('初始化失败：' + error.message + '（请确认 API 已启动并已运行最新 ETL 流水线）');
      clearDashboard();
    });
  });
})();
