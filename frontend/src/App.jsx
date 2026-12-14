import { useCallback, useEffect, useMemo, useState } from 'react';
import { Play, RotateCcw, Square, Activity } from 'lucide-react';

const initialConfig = {
  maxTicketCapacity: 10,
  noOfVendors: 3,
  totalTickets: 100,
  ticketReleaseRate: 350,
  noOfCustomers: 8,
  ticketRetrievalRate: 700,
  ticketAmount: 12,
  ticketPrice: 45
};

const fieldGroups = [
  {
    title: 'Ticket inventory',
    fields: [
      { name: 'totalTickets', label: 'Total tickets', min: 1, max: 1000 },
      { name: 'maxTicketCapacity', label: 'Pool capacity', min: 1, max: 60 },
      { name: 'ticketPrice', label: 'Ticket price', min: 1, max: 9999, prefix: '$' }
    ]
  },
  {
    title: 'Simulation actors',
    fields: [
      { name: 'noOfVendors', label: 'Vendors', min: 1, max: 10 },
      { name: 'noOfCustomers', label: 'Customers', min: 1, max: 30 },
      { name: 'ticketAmount', label: 'Tickets per customer', min: 1, max: 100 }
    ]
  },
  {
    title: 'Activity speed',
    unit: 'milliseconds',
    fields: [
      { name: 'ticketReleaseRate', label: 'Vendor release interval', min: 50, max: 5000, step: 50 },
      { name: 'ticketRetrievalRate', label: 'Customer purchase interval', min: 50, max: 5000, step: 50 }
    ]
  }
];

const emptySnapshot = {
  state: 'IDLE',
  config: null,
  ticketsReleased: 0,
  ticketsSold: 0,
  ticketsInPool: 0,
  ticketsRemainingToRelease: 0,
  activeVendors: 0,
  activeCustomers: 0,
  events: []
};

async function request(path, options = {}) {
  const response = await fetch(path, {
    ...options,
    headers: { 'Content-Type': 'application/json', ...options.headers }
  });
  const result = await response.json();
  if (!response.ok) {
    throw new Error(result.error || 'The request could not be completed.');
  }
  return result;
}

function App() {
  const [config, setConfig] = useState(initialConfig);
  const [snapshot, setSnapshot] = useState(emptySnapshot);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const isRunning = snapshot.state === 'RUNNING';
  const isConfigured = Boolean(snapshot.config);

  const refresh = useCallback(async () => {
    try {
      setSnapshot(await request('/api/ticketing'));
      setError('');
    } catch (requestError) {
      setError(requestError.message);
    }
  }, []);

  useEffect(() => {
    refresh();
    const timer = window.setInterval(refresh, 700);
    return () => window.clearInterval(timer);
  }, [refresh]);

  const updateConfig = (event) => {
    const { name, value } = event.target;
    setConfig((current) => ({ ...current, [name]: name === 'ticketPrice' ? value : Number(value) }));
  };

  const changeByStep = (name, amount, min, max) => {
    const value = Number(config[name]) || min;
    setConfig((current) => ({ ...current, [name]: Math.min(max, Math.max(min, value + amount)) }));
  };

  const runAction = async (action) => {
    setBusy(true);
    setError('');
    try {
      const next = await action();
      setSnapshot(next);
    } catch (requestError) {
      setError(requestError.message);
    } finally {
      setBusy(false);
    }
  };

  const start = () => runAction(() => request('/api/ticketing/start', {
    method: 'POST',
    body: JSON.stringify({ ...config, ticketPrice: Number(config.ticketPrice) })
  }));
  const stop = () => runAction(() => request('/api/ticketing/stop-ticketing', { method: 'POST' }));
  const reset = () => runAction(async () => {
    const next = await request('/api/ticketing/reset', { method: 'POST' });
    setConfig(initialConfig);
    return next;
  });

  const soldPercent = useMemo(() => snapshot.config
    ? Math.min(100, Math.round(snapshot.ticketsSold / snapshot.config.totalTickets * 100))
    : 0, [snapshot.config, snapshot.ticketsSold]);
  const capacity = isConfigured ? snapshot.config.maxTicketCapacity : config.maxTicketCapacity;
  const totalTickets = isConfigured ? snapshot.config.totalTickets : config.totalTickets;
  const poolSlots = Array.from({ length: capacity }, (_, index) => index < snapshot.ticketsInPool);
  const firstEventTime = snapshot.events.length ? new Date(snapshot.events[0].timestamp).getTime() : 0;
  const statusLabels = {
    IDLE: ['Ready', 'Standby', 'ready'],
    RUNNING: ['Running', 'Live', 'run'],
    COMPLETED: ['Complete', 'Complete', 'done'],
    STOPPED: ['Stopped', 'Stopped', 'stop']
  };
  const [headerStatus, feedStatus, stateClass] = statusLabels[snapshot.state] || statusLabels.IDLE;
  const salesValue = snapshot.ticketsSold * (snapshot.config?.ticketPrice ?? 0);

  return (
    <div className="wrap">
      <header className="topbar">
        <a className="brand" href="#" aria-label="Ticketflow home">ticketflow<i>.</i></a>
        <div className="meta">
          <span className="meta-local"><span className="dot on" /> Local simulator</span>
          <span className="tag"><span className={`dot st ${stateClass}`} />{headerStatus}</span>
        </div>
      </header>

      <section className="hero">
        <div>
          <h1>Event ticketing simulation</h1>
          <p className="subtitle">Watch vendors release tickets and customers compete for them in real time.</p>
        </div>
        <div className="acts">
          <button className="btn primary" type="button" onClick={isRunning ? stop : start} disabled={busy}>
            {isRunning ? <Square size={16} fill="currentColor" /> : <Play size={16} fill="currentColor" />}
            {isRunning ? 'Stop simulation' : 'Start simulation'}
          </button>
          <button className="btn square" type="button" onClick={reset} disabled={busy || isRunning} aria-label="Reset simulation">
            <RotateCcw size={18} />
          </button>
        </div>
      </section>

      {error && <div className="error-banner" role="alert">{error}</div>}

      <section className="stats" aria-label="Totals">
        <Stat label="Tickets released" value={snapshot.ticketsReleased} detail={snapshot.ticketsReleased ? `${snapshot.ticketsReleased} of ${totalTickets} in total` : 'Waiting to start'} />
        <Stat label="Tickets sold" value={snapshot.ticketsSold} detail={`${soldPercent}% of total inventory`} />
        <Stat label="In ticket pool" value={snapshot.ticketsInPool} detail={snapshot.ticketsInPool ? `${capacity - snapshot.ticketsInPool} slots free` : 'Pool is empty'} />
        <Stat label="Sales value" value={`$${salesValue.toLocaleString(undefined, { maximumFractionDigits: 2 })}`} detail="Tickets purchased" />
      </section>

      <main className="main">
        <section className="panel">
          <div className="panel-heading">
            <div><small>Setup</small><h2>Simulation controls</h2></div>
          </div>
          <div className="panel-body">
            {fieldGroups.map((group) => (
              <fieldset key={group.title} disabled={isRunning}>
                <legend>{group.title}{group.unit && <em> ({group.unit})</em>}</legend>
                <div className="fields">
                  {group.fields.map((field) => (
                    <NumberField
                      key={field.name}
                      {...field}
                      value={config[field.name]}
                      onChange={updateConfig}
                      onStep={changeByStep}
                    />
                  ))}
                </div>
              </fieldset>
            ))}

            <div className="pool">
              <div className="row"><span>Ticket pool occupancy</span><b>{snapshot.ticketsInPool} / {capacity}</b></div>
              <div className="cells" aria-label={`${snapshot.ticketsInPool} of ${capacity} ticket slots occupied`}>
                {poolSlots.map((filled, index) => <span className={filled ? 'filled' : ''} key={index} />)}
              </div>
              <p className="hint">Vendors wait when the pool is full. Customers wait when it is empty.</p>
            </div>
            <div className="go-wrap">
              <button className="btn primary wide" type="button" onClick={isRunning ? stop : start} disabled={busy}>
                {isRunning ? <Square size={16} fill="currentColor" /> : <Play size={16} fill="currentColor" />}
                {isRunning ? 'Stop simulation' : isConfigured ? 'Run again' : 'Start simulation'}
              </button>
            </div>
          </div>
        </section>

        <section className="panel">
          <div className="panel-heading">
            <div><small>Live feed</small><h2>Simulation activity</h2></div>
            <span className="tag"><span className={`dot st ${stateClass}`} />{feedStatus}</span>
          </div>
          <div className="mini">
            <MiniStat label="Active vendors" value={snapshot.activeVendors} />
            <MiniStat label="Active customers" value={snapshot.activeCustomers} />
            <MiniStat label="Yet to release" value={snapshot.ticketsRemainingToRelease} />
          </div>
          <div className="progress">
            <div className="row"><span>Overall sales progress</span><b>{soldPercent}%</b></div>
            <div className="bar"><div style={{ width: `${soldPercent}%` }} /></div>
          </div>
          <div className="event-heading"><div className="row"><b>Recent events</b><span>{snapshot.events.length} / 100</span></div></div>
          <ul className="events" aria-live="polite">
            {snapshot.events.length === 0 ? (
              <li className="empty-event">
                <span className="empty-mark"><Activity size={22} /></span>
                <strong>Nothing happening yet</strong>
                <span>Start the simulation to see ticket activity appear here.</span>
              </li>
            ) : [...snapshot.events].reverse().map((event) => (
              <EventRow key={event.id} event={event} startTime={firstEventTime} />
            ))}
          </ul>
        </section>
      </main>

      <footer>
        <span><span className={`dot st ${stateClass}`} /> {snapshot.state === 'RUNNING' ? 'Simulation running' : snapshot.state === 'COMPLETED' ? 'Simulation finished' : snapshot.state === 'STOPPED' ? 'Simulation stopped' : 'Simulation engine ready'}</span>
      </footer>
    </div>
  );
}

function Stat({ label, value, detail }) {
  return <div className="stat"><span>{label}</span><b>{value}</b><small>{detail}</small></div>;
}

function MiniStat({ label, value }) {
  return <div><span>{label}</span><b>{value}</b></div>;
}

function NumberField({ name, label, min, max, step = 1, prefix, value, onChange, onStep }) {
  return (
    <div className="field">
      <label htmlFor={name}>{label}</label>
      <div className="number-control">
        {prefix && <i>{prefix}</i>}
        <input id={name} name={name} type="number" value={value} min={min} max={max} step={step} onChange={onChange} />
        <button type="button" onClick={() => onStep(name, -step, min, max)} aria-label={`Decrease ${label}`}>−</button>
        <button type="button" onClick={() => onStep(name, step, min, max)} aria-label={`Increase ${label}`}>+</button>
      </div>
    </div>
  );
}

function EventRow({ event, startTime }) {
  const kind = event.type === 'RELEASE' ? 'rel' : event.type === 'PURCHASE' ? 'sold' : 'done';
  const label = event.type === 'RELEASE' ? 'Released' : event.type === 'PURCHASE' ? 'Sold' : 'Done';
  const elapsed = Math.max(0, (new Date(event.timestamp).getTime() - startTime) / 1000).toFixed(1);
  return (
    <li>
      <time>{elapsed}s</time>
      <b className={`event-kind ${kind}`}>{label}</b>
      <span>{event.message}</span>
    </li>
  );
}

export default App;
