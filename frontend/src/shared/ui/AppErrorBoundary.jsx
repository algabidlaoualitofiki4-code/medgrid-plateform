import { Component } from 'react';
import { ProblemAlert } from '../../views/ProblemAlert';

export class AppErrorBoundary extends Component {
  state = { error: null };

  static getDerivedStateFromError(error) {
    return { error };
  }

  render() {
    if (this.state.error) {
      return (
        <main className="page-content" role="alert">
          <ProblemAlert error={{
            title: 'Une vue n’a pas pu être affichée',
            detail: 'Le module est isolé. Rechargez-le ou revenez au tableau de bord.',
          }} />
          <button className="ui-button ui-button-secondary" type="button" onClick={() => this.setState({ error: null })}>
            Réessayer le rendu
          </button>
        </main>
      );
    }
    return this.props.children;
  }
}
