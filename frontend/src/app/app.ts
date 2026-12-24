import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { ToastHostComponent } from './core/errors/toast-host.component';
import { IdleWarningComponent } from './core/session/idle-warning.component';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, ToastHostComponent, IdleWarningComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './app.html',
  styleUrl: './app.scss',
})
export class App {}
